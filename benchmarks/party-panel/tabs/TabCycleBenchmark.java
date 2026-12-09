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

public final class TabCycleBenchmark {
    private static final ThreadMXBean METER = (ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static final CountingQueue QUEUE = new CountingQueue();
    private static PlayerPanel card;
    private static PlayerBanner banner;
    private static MouseEvent press;
    private static int spriteLoads;
    private static int itemLoads;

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
        private final int edges;
        private final boolean verify;
        private final CountDownLatch done = new CountDownLatch(1);
        private int progress;
        private boolean started;
        private long wallStart, cpuStart, bytesStart, eventsStart, drivers, cpu, nanos, bytes, callbacks;
        private Throwable failed;
        Phase(int cycles, boolean verify) { this.edges = Math.multiplyExact(cycles, 2); this.verify = verify; }
        @Override public void run() {
            try {
                if (QUEUE.failure != null) throw new AssertionError("callback exception", QUEUE.failure);
                // Let any events posted by earlier callbacks finish before the next click or end marker.
                if (started) drivers++;
                if (QUEUE.peekEvent() != null) { EventQueue.invokeLater(this); return; }
                if (verify) verifyState(progress % 2 == 0);
                if (!started) {
                    started = true;
                    bytesStart = METER.getThreadAllocatedBytes(Thread.currentThread().getId());
                    cpuStart = METER.getCurrentThreadCpuTime();
                    wallStart = System.nanoTime();
                    eventsStart = QUEUE.invocations;
                }
                if (progress == edges) {
                    nanos = System.nanoTime() - wallStart;
                    cpu = METER.getCurrentThreadCpuTime() - cpuStart;
                    bytes = METER.getThreadAllocatedBytes(Thread.currentThread().getId()) - bytesStart;
                    callbacks = QUEUE.invocations - eventsStart - drivers;
                    done.countDown();
                    return;
                }
                banner.dispatchEvent(press);
                progress++;
                EventQueue.invokeLater(this);
            } catch (Throwable t) { failed = t; done.countDown(); }
        }
        void execute() throws Exception {
            EventQueue.invokeLater(this);
            if (!done.await(5, TimeUnit.MINUTES)) throw new AssertionError("EDT phase timed out");
            if (failed != null) throw new AssertionError(failed);
        }
    }

    private static <T> T proxy(Class<T> type, java.lang.reflect.InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(TabCycleBenchmark.class.getClassLoader(), new Class<?>[]{type}, handler));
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
            @Override public void invokeLater(Runnable r) { r.run(); }
        };
        Constructor<SpriteManager> sc = SpriteManager.class.getDeclaredConstructor(Client.class, ClientThread.class, InfoBoxManager.class);
        sc.setAccessible(true);
        SpriteManager sprites = sc.newInstance(client, ct, null);
        ScheduledExecutorService dormantExecutor = proxy(ScheduledExecutorService.class, (p,m,a)->null);
        Constructor<ItemManager> ic = ItemManager.class.getDeclaredConstructor(Client.class, ScheduledExecutorService.class, ClientThread.class, EventBus.class, ItemClient.class, RuneLiteConfig.class);
        ic.setAccessible(true);
        ItemManager items = ic.newInstance(client, dormantExecutor, ct, new EventBus(), null, null);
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
        PartyPanelConfig cfg = proxy(PartyPanelConfig.class, (p,m,a) -> {
            if (m.getReturnType() == boolean.class) return m.getName().equals("autoExpandMembers") || m.getName().equals("displayPlayerWorlds");
            throw new AssertionError("Unstubbed config "+m.getName());
        });
        SwingUtilities.invokeAndWait(() -> {
            card = new PlayerPanel(player, cfg, sprites, items);
            banner = card.getBanner();
            press = new MouseEvent(banner, MouseEvent.MOUSE_PRESSED, 1, MouseEvent.BUTTON1_DOWN_MASK, 4, 4, 1, false, MouseEvent.BUTTON1);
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
    private static void verifyState(boolean expanded) {
        MaterialTabGroup tabs = visibleTabs(card);
        if ((tabs != null) != expanded) throw new AssertionError("incorrect expansion state: "+expanded);
        if (!expanded) return;
        if (tabs.getComponentCount()!=4) throw new AssertionError("expected 4 tabs");
        MaterialTab tab=tabs.getTab(0);
        if (!tab.isSelected() || !(tab.getContent() instanceof PlayerInventoryPanel)) throw new AssertionError("inventory not selected");
        PlayerInventoryPanel inv=(PlayerInventoryPanel) tab.getContent();
        if (inv.getComponentCount()!=28) throw new AssertionError("slot count");
        for (int i=0;i<28;i++) if ((((JLabel)inv.getComponent(i)).getIcon()!=null) != (i<14)) throw new AssertionError("inventory slot "+i);
    }

    public static void main(String[] args) throws Exception {
        Locale.setDefault(Locale.ROOT);
        if (!METER.isThreadCpuTimeSupported() || !METER.isThreadAllocatedMemorySupported()) throw new IllegalStateException("JVM counters unavailable");
        METER.setThreadCpuTimeEnabled(true);
        METER.setThreadAllocatedMemoryEnabled(true);
        Toolkit.getDefaultToolkit().getSystemEventQueue().push(QUEUE);
        initialize();
        Phase functional = new Phase(2,true);
        functional.execute();
        if (args[1].equals("check")) {
            System.out.printf("CHECK %s passed, %d extra AWT invocation callbacks across 2 cycles, initialized sprite loads=%d item loads=%d%n",args[0],functional.callbacks,spriteLoads,itemLoads);
            return;
        }
        int warmup=Integer.parseInt(args[1]);
        int cycles=Integer.parseInt(args[2]);
        new Phase(warmup,false).execute();
        int beforeSprites=spriteLoads, beforeItems=itemLoads;
        Phase measured = new Phase(cycles,false);
        measured.execute();
        if (spriteLoads!=beforeSprites || itemLoads!=beforeItems) throw new AssertionError("uncached sprite or item during timing");
        SwingUtilities.invokeAndWait(() -> verifyState(true));
        System.out.printf("RESULT,%s,%d,%d,%.4f,%.4f,%.4f,%.4f%n",args[0],warmup,cycles,measured.nanos/(cycles*1000.0),measured.cpu/(cycles*1000.0),measured.bytes/(double)cycles,measured.callbacks/(double)cycles);
    }
}
