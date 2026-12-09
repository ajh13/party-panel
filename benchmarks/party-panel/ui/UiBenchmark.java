package thestonedturtle.partypanel;

import com.google.common.cache.Cache;
import com.google.common.cache.LoadingCache;
import com.sun.management.ThreadMXBean;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.event.ContainerAdapter;
import java.awt.event.ContainerEvent;
import java.awt.image.BufferedImage;
import java.beans.PropertyChangeListener;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.Predicate;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.party.PartyMember;
import net.runelite.client.party.messages.PartyData;
import net.runelite.client.util.AsyncBufferedImage;
import thestonedturtle.partypanel.data.GameItem;
import thestonedturtle.partypanel.data.PartyPlayer;
import thestonedturtle.partypanel.data.Stats;
import thestonedturtle.partypanel.ui.PlayerInventoryPanel;

public class UiBenchmark
{
	private static final int BLOCK = 100;
	private static final int VALIDATION_UPDATES = 100;
	private static final ThreadMXBean THREADS = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
	private final PartyData[] events = new PartyData[100];
	private final PartyPlayer player = new PartyPlayer();
	private final Set<Long> spriteKeys = new HashSet<>();
	private PartyPanel sidebar;
	private PlayerInventoryPanel inventory;
	private JLabel energy;
	private SpriteManager sprites;
	private Cache<Long, BufferedImage> spriteCache;
	private long edtId;

	private UiBenchmark() throws Exception
	{
		for (int i = 0; i < events.length; i++)
		{
			PartyData event = new PartyData();
			event.setRunEnergy(i);
			event.setMemberId(42L);
			events[i] = event;
		}

		Constructor<PartyMember> ctor = PartyMember.class.getDeclaredConstructor(long.class);
		ctor.setAccessible(true);
		PartyMember member = ctor.newInstance(42L);
		field(PartyMember.class, "displayName").set(member, "Benchmark player");
		player.setMember(member);
		player.setStats(new Stats());
		player.setWorld(325);
		player.setSpellbook(1);
		GameItem[] items = new GameItem[28];
		Arrays.fill(items, 0, 7, new GameItem(385, 1, "Shark", false));
		Arrays.fill(items, 7, 11, new GameItem(2434, 1, "Prayer potion(4)", false));
		items[11] = new GameItem(952, 1, "Spade", false);
		items[12] = new GameItem(995, 10000, "Coins", true);
		items[13] = new GameItem(563, 100, "Law rune", true);
		player.setInventory(items);

		PartyPanelConfig config = new PartyPanelConfig()
		{
			public boolean autoExpandMembers() { return true; }
			public void setPreviousPartyId(String value) { }
		};
		PartyPanelPlugin plugin = new PartyPanelPlugin()
		{
			@Override public boolean isInParty() { return true; }
			@Override public PartyPanelConfig getConfig() { return config; }
			@Override public String getPartyPassphrase() { return "benchmark"; }
		};
		sprites = createSpriteManager();
		plugin.spriteManager = sprites;
		plugin.itemManager = createItemManager(items);
		SwingUtilities.invokeAndWait(() ->
		{
			edtId = Thread.currentThread().getId();
			sidebar = new PartyPanel(plugin);
			Dispatch.update(sidebar, player, events[0]);
		});
		drain();
		SwingUtilities.invokeAndWait(() ->
		{
			// The inventory object must actually be present in the expanded view.
			inventory = (PlayerInventoryPanel) find(sidebar, PlayerInventoryPanel.class::isInstance);
			if (inventory == null || inventory.getComponentCount() != 28)
				throw new AssertionError("Expanded inventory is absent");
			int occupied = 0;
			for (Component slot : inventory.getComponents())
				if (((JLabel) slot).getIcon() != null) occupied++;
			if (occupied != 14) throw new AssertionError("Expected 14 occupied slots, found " + occupied);
			JPanel runStat = (JPanel) find(sidebar, c -> c instanceof JPanel && "Run Energy".equals(((JPanel) c).getToolTipText()));
			energy = (JLabel) find(runStat, c -> c instanceof JLabel && !((JLabel) c).getText().isEmpty());
			if (energy == null) throw new AssertionError("Energy text label is absent");
		});
		// Replace the setup-only recording proxy with RuneLite's real sprite cache.
		field(SpriteManager.class, "cache").set(sprites, spriteCache);
	}

	private static Field field(Class<?> type, String name) throws ReflectiveOperationException
	{
		Field field = type.getDeclaredField(name);
		field.setAccessible(true);
		return field;
	}

	private static Component find(Container parent, Predicate<Component> wanted)
	{
		for (Component child : parent.getComponents())
		{
			if (wanted.test(child)) return child;
			if (child instanceof Container)
			{
				Component result = find((Container) child, wanted);
				if (result != null) return result;
			}
		}
		return null;
	}

	private static BufferedImage fixtureImage()
	{
		BufferedImage image = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		graphics.fillOval(2, 2, 28, 28);
		graphics.dispose();
		return image;
	}

	@SuppressWarnings("unchecked")
	private SpriteManager createSpriteManager() throws Exception
	{
		Constructor<?> ctor = SpriteManager.class.getDeclaredConstructors()[0];
		ctor.setAccessible(true);
		SpriteManager manager = (SpriteManager) ctor.newInstance(null, null, null);
		Field cacheField = field(SpriteManager.class, "cache");
		spriteCache = (Cache<Long, BufferedImage>) cacheField.get(manager);
		BufferedImage fixture = fixtureImage();
		Cache<?, ?> recording = (Cache<?, ?>) Proxy.newProxyInstance(Cache.class.getClassLoader(),
			new Class<?>[]{Cache.class}, (proxy, method, args) ->
			{
				if (!"getIfPresent".equals(method.getName())) throw new AssertionError(method);
				Long key = (Long) args[0];
				spriteKeys.add(key);
				spriteCache.put(key, fixture);
				return fixture;
			});
		cacheField.set(manager, recording);
		return manager;
	}

	@SuppressWarnings("unchecked")
	private static ItemManager createItemManager(GameItem[] items) throws Exception
	{
		// Suppress RuneLite's background price/stats fetches. The real lookup cache is used.
		ScheduledExecutorService scheduler = (ScheduledExecutorService) Proxy.newProxyInstance(
			ScheduledExecutorService.class.getClassLoader(), new Class<?>[]{ScheduledExecutorService.class},
			(proxy, method, args) -> null);
		Constructor<?> ctor = ItemManager.class.getDeclaredConstructors()[0];
		ctor.setAccessible(true);
		ItemManager manager = (ItemManager) ctor.newInstance(null, scheduler, null, new EventBus(), null, null);
		LoadingCache<Object, AsyncBufferedImage> cache = (LoadingCache<Object, AsyncBufferedImage>) field(ItemManager.class, "itemImages").get(manager);
		Constructor<?> key = Class.forName("net.runelite.client.game.ItemManager$ImageKey").getDeclaredConstructor(int.class, int.class, boolean.class);
		key.setAccessible(true);
		for (GameItem item : items)
		{
			if (item == null) continue;
			Object cacheKey = key.newInstance(item.getId(), item.getQty(), item.isStackable());
			if (cache.getIfPresent(cacheKey) != null) continue;
			AsyncBufferedImage image = new AsyncBufferedImage(null, 36, 32, BufferedImage.TYPE_INT_ARGB);
			Graphics2D graphics = image.createGraphics();
			graphics.drawImage(fixtureImage(), 0, 0, null);
			graphics.dispose();
			image.loaded();
			cache.put(cacheKey, image);
		}
		return manager;
	}

	private static void drain() throws Exception
	{
		// Construction posts nested tab/slot setup tasks. Settle them before measurement.
		for (int i = 0; i < 6; i++) SwingUtilities.invokeAndWait(() -> {});
	}

	private void update(int i)
	{
		PartyData event = events[i % events.length];
		player.getStats().setRunEnergy(event.getRunEnergy());
		Dispatch.update(sidebar, player, event);
	}

	private int[] validate() throws Exception
	{
		int[] counts = new int[3];
		SwingUtilities.invokeAndWait(() ->
		{
			ContainerAdapter slots = new ContainerAdapter()
			{
				public void componentAdded(ContainerEvent e) { counts[0]++; }
				public void componentRemoved(ContainerEvent e) { counts[1]++; }
			};
			PropertyChangeListener text = e -> counts[2]++;
			inventory.addContainerListener(slots);
			energy.addPropertyChangeListener("text", text);
			for (int i = 1; i <= VALIDATION_UPDATES; i++) update(i);
			energy.removePropertyChangeListener("text", text);
			inventory.removeContainerListener(slots);
			if (counts[2] != VALIDATION_UPDATES) throw new AssertionError("Energy changes: " + counts[2]);
		});
		drain();
		return counts;
	}

	private long[] measure(int total) throws Exception
	{
		CountDownLatch finished = new CountDownLatch(1);
		long[] elapsed = new long[3];
		// Each block posts its successor after all callbacks enqueued by those updates.
		// A final queue turn includes the last block's sprite applications in the result.
		class Blocks implements Runnable
		{
			int i = 0;
			public void run()
			{
				if (i == 0)
				{
					elapsed[0] = System.nanoTime();
					elapsed[1] = THREADS.getCurrentThreadCpuTime();
					elapsed[2] = THREADS.getThreadAllocatedBytes(edtId);
				}
				if (i == total)
				{
					elapsed[2] = THREADS.getThreadAllocatedBytes(edtId) - elapsed[2];
					elapsed[1] = THREADS.getCurrentThreadCpuTime() - elapsed[1];
					elapsed[0] = System.nanoTime() - elapsed[0];
					finished.countDown();
					return;
				}
				int until = Math.min(i + BLOCK, total);
				while (i < until) update(++i);
				SwingUtilities.invokeLater(this);
			}
		}
		SwingUtilities.invokeLater(new Blocks());
		if (!finished.await(180, java.util.concurrent.TimeUnit.SECONDS)) throw new IllegalStateException("Swing queue timed out");
		return elapsed;
	}

	private static long garbageCollections()
	{
		long count = 0;
		for (GarbageCollectorMXBean bean : ManagementFactory.getGarbageCollectorMXBeans())
			count += Math.max(0L, bean.getCollectionCount());
		return count;
	}

	public static void main(String[] args) throws Exception
	{
		THREADS.setThreadCpuTimeEnabled(true);
		THREADS.setThreadAllocatedMemoryEnabled(true);
		UiBenchmark fixture = new UiBenchmark();
		int[] counts = fixture.validate();
		int expected = Dispatch.REBUILDS_INVENTORY ? 28 * VALIDATION_UPDATES : 0;
		if (counts[0] != expected || counts[1] != expected)
			throw new AssertionError("Inventory events: " + Arrays.toString(counts));
		if ("check".equals(args[1]))
		{
			System.out.printf("PASS %s slots +/- %d/%d, energy changes %d, distinct warm sprite IDs %d%n",
				args[0], counts[0], counts[1], counts[2], fixture.spriteKeys.size());
			return;
		}
		int warmup = Integer.parseInt(args[1]);
		int measured = Integer.parseInt(args[2]);
		fixture.measure(warmup);
		long gcBefore = garbageCollections();
		long[] m = fixture.measure(measured);
		long gc = garbageCollections() - gcBefore;
		System.out.printf(java.util.Locale.ROOT, "RESULT,%s,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d%n",
			args[0], warmup, measured, m[0], m[1], m[2], gc, counts[0], counts[1], counts[2], fixture.spriteKeys.size());
	}
}
