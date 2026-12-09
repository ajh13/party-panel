import com.sun.management.ThreadMXBean;
import java.awt.*;
import java.awt.event.InvocationEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import javax.swing.*;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Skill;
import net.runelite.api.SpritePixels;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.RuneLiteConfig;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.game.ItemClient;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.party.PartyMember;
import net.runelite.client.ui.components.materialtabs.MaterialTab;
import net.runelite.client.ui.components.materialtabs.MaterialTabGroup;
import net.runelite.client.ui.overlay.infobox.InfoBoxManager;
import thestonedturtle.partypanel.PartyPanelConfig;
import thestonedturtle.partypanel.data.*;
import thestonedturtle.partypanel.ui.*;

public final class EquipmentBenchmark {
    private static final ThreadMXBean METER = (ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static final CountingQueue QUEUE = new CountingQueue();
    private static PlayerPanel card;
    private static PartyPlayer model;
    private static final net.runelite.client.party.messages.PartyData DELTA = new net.runelite.client.party.messages.PartyData();
    private static int spriteLoads, itemLoads;
    private static long lookups, imageCallbacks;
    private static final java.util.concurrent.ConcurrentLinkedQueue<Runnable> GAME_TASKS = new java.util.concurrent.ConcurrentLinkedQueue<>();
    private static final java.util.concurrent.ExecutorService GAME = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r,"benchmark-game-thread");
        t.setDaemon(true);
        return t;
    });

    private static void drainGameThenEdt(Runnable next) {
        GAME.execute(() -> {
            try {
                Runnable cb;
                while ((cb = GAME_TASKS.poll()) != null) cb.run();
            } catch (Throwable t) { QUEUE.failure = t; }
            EventQueue.invokeLater(next);
        });
    }

    private static final class CountingQueue extends EventQueue {
        long invocations;
        Throwable failure;
        @Override protected void dispatchEvent(AWTEvent event) {
            if (event instanceof InvocationEvent) invocations++;
            try { super.dispatchEvent(event); } catch (Throwable t) {
                failure = t;
                t.printStackTrace();
            }
        }
    }

    private static final class Phase implements Runnable {
        final int updates;
        final CountDownLatch done = new CountDownLatch(1);
        int progress;
        boolean started;
        long wallStart,cpuStart,bytesStart,lookupsStart,callbacksStart;
        long wall,cpu,bytes,images,callbacks;
        Throwable failed;
        Phase(int updates) { this.updates=updates; }
        @Override public void run() {
            try {
                if (QUEUE.failure!=null) throw new AssertionError("callback exception", QUEUE.failure);
                if (QUEUE.peekEvent()!=null) { EventQueue.invokeLater(this); return; }
                if (!started) {
                    started=true;
                    bytesStart=METER.getThreadAllocatedBytes(Thread.currentThread().getId());
                    cpuStart=METER.getCurrentThreadCpuTime();
                    lookupsStart=lookups; callbacksStart=imageCallbacks;
                    wallStart=System.nanoTime();
                }
                if (progress==updates) {
                    wall=System.nanoTime()-wallStart;
                    cpu=METER.getCurrentThreadCpuTime()-cpuStart;
                    bytes=METER.getThreadAllocatedBytes(Thread.currentThread().getId())-bytesStart;
                    images=lookups-lookupsStart; callbacks=imageCallbacks-callbacksStart;
                    done.countDown(); return;
                }
                card.update(DELTA);
                progress++;
                // Both revisions receive one event-queue↔game-thread handoff per simulated update.
                // Any RuneLite client-thread image callbacks run before the next UI update.
                drainGameThenEdt(this);
            } catch(Throwable t) { failed=t; done.countDown(); }
        }
        void execute() throws Exception {
            drainGameThenEdt(this);
            if(!done.await(5,TimeUnit.MINUTES)) throw new AssertionError("benchmark timed out");
            if(failed!=null) throw new AssertionError(failed);
        }
    }

    private static <T> T proxy(Class<T> type, java.lang.reflect.InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(EquipmentBenchmark.class.getClassLoader(), new Class<?>[]{type}, handler));
    }
    private static BufferedImage sampleImage() {
        BufferedImage image = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        for (int y=2; y<30; y++) for (int x=2; x<30; x++) {
            image.setRGB(x,y, 0xff000000 | ((x*7)<<16) | ((y*8)<<8) | x+y);
        }
        return image;
    }

    private static void initialize() throws Exception {
        BufferedImage pixelImage = sampleImage();
        SpritePixels pixels = proxy(SpritePixels.class, (p, m, args) -> {
            if (!m.getName().equals("toBufferedImage")) throw new AssertionError(m.getName());
            if (args == null || args.length == 0) return pixelImage;
            Graphics2D g = ((BufferedImage)args[0]).createGraphics();
            try { g.drawImage(pixelImage, 0, 0, null); } finally { g.dispose(); }
            return null;
        });
        Client client = proxy(Client.class, (p,m,a) -> {
            switch (m.getName()) {
                case "getGameState": return GameState.LOGGED_IN;
                case "isClientThread": return true;
                case "getIndexSprites": return null;
                case "getSprites": spriteLoads++; return new SpritePixels[]{pixels};
                case "createItemSprite": itemLoads++; return pixels;
                default: throw new AssertionError("Unstubbed Client."+m.getName());
            }
        });
        ClientThread ct = new ClientThread() {
            @Override public void invoke(BooleanSupplier f) {
                if (!f.getAsBoolean()) throw new AssertionError("unexpected retry");
            }
            @Override public void invokeLater(Runnable r) { imageCallbacks++; GAME_TASKS.add(r); }
        };
        Constructor<SpriteManager> sc = SpriteManager.class.getDeclaredConstructor(Client.class, ClientThread.class, InfoBoxManager.class);
        sc.setAccessible(true);
        SpriteManager sprites = sc.newInstance(client, ct, null);
        ScheduledExecutorService dormantExecutor = proxy(ScheduledExecutorService.class, (p,m,a)->null);
        Constructor<ItemManager> ic = ItemManager.class.getDeclaredConstructor(Client.class, ScheduledExecutorService.class, ClientThread.class, EventBus.class, ItemClient.class, RuneLiteConfig.class);
        ic.setAccessible(true);
        ItemManager items = ic.newInstance(client, dormantExecutor, ct, new EventBus(), null, null);
        Field cache = ItemManager.class.getDeclaredField("itemImages");
        cache.setAccessible(true);
        com.google.common.cache.LoadingCache original = (com.google.common.cache.LoadingCache) cache.get(items);
        cache.set(items, new com.google.common.cache.ForwardingLoadingCache.SimpleForwardingLoadingCache<Object,Object>(original) {
            @Override public Object get(Object key) throws java.util.concurrent.ExecutionException {
                lookups++;
                return super.get(key);
            }
        });
        Constructor<PartyMember> pc = PartyMember.class.getDeclaredConstructor(long.class);
        pc.setAccessible(true);
        PartyMember member = pc.newInstance(7L);
        Field name = PartyMember.class.getDeclaredField("displayName");
        name.setAccessible(true);
        name.set(member, "Benchmark");
        PartyPlayer player = new PartyPlayer();
        player.setMember(member);
        Stats stats = new Stats();
        for (Skill s : Skill.values()) {
            stats.getBaseLevels().put(s, 75);
            stats.getBoostedLevels().put(s, 75);
        }
        stats.recalculateCombatLevel();
        stats.setRunEnergy(80);
        stats.setSpecialPercent(100);
        player.setStats(stats);
        player.setPrayers(new Prayers());
        player.setWorld(301);
        player.setSpellbook(0);
        GameItem[] inv = new GameItem[28];
        for (int i=0;i<14;i++) inv[i]=new GameItem(1000+i,1,"Fixture item "+i,false);
        player.setInventory(inv);
        model = player;
        GameItem[] gear = new GameItem[14];
        int[] displayedSlots={0,1,2,3,4,5,7,9,10,12,13};
        for (int i:displayedSlots) gear[i]=new GameItem(2000+i,1,"Worn "+i,false);
        player.setEquipment(gear);
        player.getQuiver().setInInventory(true);
        player.getQuiver().setQuiverAmmo(new GameItem(882,50,"Bronze arrow",true));
        DELTA.setInv(new int[]{995,1});
        PartyPanelConfig cfg = proxy(PartyPanelConfig.class, (p,m,a) -> {
            if (m.getReturnType() == boolean.class) return m.getName().equals("autoExpandMembers") || m.getName().equals("displayPlayerWorlds");
            throw new AssertionError("Unstubbed config "+m.getName());
        });
        SwingUtilities.invokeAndWait(() -> {
            card = new PlayerPanel(player, cfg, sprites, items);
        });
    }

    private static MaterialTabGroup visibleTabs(Component component) {
        if (!component.isVisible()) return null;
        if (component instanceof MaterialTabGroup) return (MaterialTabGroup) component;
        if (component instanceof Container) {
            for (Component child : ((Container) component).getComponents()) {
                MaterialTabGroup found = visibleTabs(child);
                if (found != null) return found;
            }
        }
        return null;
    }
    private static void selectEquipment() {
        MaterialTabGroup tabs=visibleTabs(card);
        if(tabs==null || tabs.getComponentCount()!=4) throw new AssertionError("missing tab group");
        for(Component child:tabs.getComponents()) {
            MaterialTab tab=(MaterialTab) child;
            if ("Equipment".equals(tab.getToolTipText())) { tabs.select(tab); return; }
        }
        throw new AssertionError("Equipment tab missing");
    }
    private static void verifyGear() {
        MaterialTabGroup tabs=visibleTabs(card);
        for(Component child:tabs.getComponents()) {
            MaterialTab tab=(MaterialTab)child;
            if(!tab.isSelected() || !"Equipment".equals(tab.getToolTipText())) continue;
            Component[] slots=tab.getContent().getComponents();
            if(slots.length!=12)throw new AssertionError("expected 12 slots");
            for(Component slot:slots) if(!slot.isVisible() || ((JLabel)slot).getIcon()==null || ((JLabel)slot).getToolTipText()==null) throw new AssertionError("missing visible gear");
            return;
        }
        throw new AssertionError("equipment is not selected");
    }

    public static void main(String[] args) throws Exception {
        Locale.setDefault(Locale.ROOT);
        if (!METER.isThreadCpuTimeSupported() || !METER.isThreadAllocatedMemorySupported()) throw new IllegalStateException("JVM counters unavailable");
        METER.setThreadCpuTimeEnabled(true);
        METER.setThreadAllocatedMemoryEnabled(true);
        Toolkit.getDefaultToolkit().getSystemEventQueue().push(QUEUE);
        initialize();
        new Phase(0).execute(); // finish initial sprite callbacks
        SwingUtilities.invokeAndWait(EquipmentBenchmark::selectEquipment);
        new Phase(0).execute();
        SwingUtilities.invokeAndWait(EquipmentBenchmark::verifyGear);
        Phase functional = new Phase(2);
        functional.execute();
        if(args[1].equals("check")) {
            System.out.printf("CHECK %s: 12 occupied equipment slots, 2 inventory updates, %d cached image lookups, %d client image callbacks%n",args[0],functional.images,functional.callbacks);
            return;
        }
        int warmup=Integer.parseInt(args[1]);
        int updates=Integer.parseInt(args[2]);
        new Phase(warmup).execute();
        int beforeSprites=spriteLoads, beforeItems=itemLoads;
        Phase measured=new Phase(updates); measured.execute();
        if(spriteLoads!=beforeSprites || itemLoads!=beforeItems) throw new AssertionError("uncached images in measurement");
        SwingUtilities.invokeAndWait(EquipmentBenchmark::verifyGear);
        System.out.printf("RESULT,%s,%d,%d,%.4f,%.4f,%.4f,%.4f,%.4f%n",args[0],warmup,updates,measured.wall/(updates*1000.0),measured.cpu/(updates*1000.0),measured.bytes/(double)updates,measured.images/(double)updates,measured.callbacks/(double)updates);
    }
}
