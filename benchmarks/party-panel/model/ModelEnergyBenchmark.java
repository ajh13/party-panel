import com.sun.management.ThreadMXBean;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Constructor;
import java.lang.reflect.Proxy;
import java.util.EnumSet;
import java.util.Locale;
import java.util.concurrent.ScheduledExecutorService;
import javassist.ClassPool;
import javassist.CtClass;
import javassist.CtNewMethod;
import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.Prayer;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.RuneLiteConfig;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.game.ItemClient;
import net.runelite.client.game.ItemManager;
import net.runelite.client.party.PartyMember;
import net.runelite.client.party.messages.PartyData;
import thestonedturtle.partypanel.data.GameItem;
import thestonedturtle.partypanel.data.PartyPlayer;

/** A steady-state member-model benchmark. Run run.ps1 to compile a direct-call adapter for each revision. */
public final class ModelEnergyBenchmark
{
    // Accessed by the generated constant-time fake Client. The checksum and lookup counts are validated each sample.
    public static ItemComposition definition;
    public static long lookups;
    private static final VarHandle ENERGY = memberHandle("runEnergy", int.class);
    private final PartyData[] updates = {new PartyData(), new PartyData()};
    private final PartyMember member;
    private final PartyPlayer player;
    private final ItemManager manager;

    private static VarHandle memberHandle(String name, Class<?> type)
    {
        try
        {
            return MethodHandles.privateLookupIn(PartyMember.class, MethodHandles.lookup())
                .findVarHandle(PartyMember.class, name, type);
        }
        catch (ReflectiveOperationException ex)
        {
            throw new IllegalStateException(ex);
        }
    }

    // Generate simple JVM methods for the game API calls. A reflection proxy would box item IDs
    // and create argument arrays in this hot path. No game assets or network are involved.
    private static <T> T gameFixture(Class<T> type, String... methods) throws Exception
    {
        ClassPool pool = ClassPool.getDefault();
        CtClass fixture = pool.makeClass("ModelBenchmark" + type.getSimpleName());
        fixture.addInterface(pool.get(type.getName()));
        for (String method : methods)
        {
            fixture.addMethod(CtNewMethod.make(method, fixture));
        }
        return type.cast(MethodHandles.lookup().defineClass(fixture.toBytecode()).getDeclaredConstructor().newInstance());
    }

    private ModelEnergyBenchmark() throws Exception
    {
        definition = gameFixture(ItemComposition.class,
            "public String getName() { return \"Fixture item\"; }",
            "public boolean isStackable() { return false; }");
        Client client = gameFixture(Client.class,
            "public net.runelite.api.ItemComposition getItemDefinition(int id) {"
                + "ModelEnergyBenchmark.lookups++; return ModelEnergyBenchmark.definition; }");

        // ItemManager normally schedules price downloads in its constructor. This setup-only
        // scheduler discards those tasks; its real getItemComposition() delegates to our client.
        ScheduledExecutorService scheduler = (ScheduledExecutorService) Proxy.newProxyInstance(
            getClass().getClassLoader(), new Class<?>[]{ScheduledExecutorService.class},
            (proxy, method, args) -> null);
        Constructor<ItemManager> im = ItemManager.class.getDeclaredConstructor(Client.class,
            ScheduledExecutorService.class, ClientThread.class, EventBus.class, ItemClient.class, RuneLiteConfig.class);
        im.setAccessible(true);
        manager = im.newInstance(client, scheduler, null, new EventBus(), null, null);
        Constructor<PartyMember> ctor = PartyMember.class.getDeclaredConstructor(long.class);
        ctor.setAccessible(true);
        member = ctor.newInstance(17L);
        Item[] items = new Item[28];
        for (int i = 0; i < items.length; i++)
        {
            items[i] = new Item(1000 + i, 1);
        }
        memberHandle("inv", Item[].class).set(member, items);
        memberHandle("prayers", java.util.Set.class).set(member, EnumSet.noneOf(Prayer.class));
        player = new PartyPlayer(member, manager);
        if (lookups != 28 || player.getInventory().length != 28)
        {
            throw new AssertionError("Initial hydration did not populate all 28 slots");
        }
        updates[0].setRunEnergy(90);
        updates[1].setRunEnergy(80);
    }

    private long batch(int operations)
    {
        long checksum = 0;
        for (int i = 0; i < operations; i++)
        {
            PartyData delta = updates[i & 1];
            ENERGY.set(member, delta.getRunEnergy().intValue());
            RevisionUpdate.apply(player, member, manager, delta);
            checksum += player.getStats().getRunEnergy();
        }
        return checksum;
    }

    public static void main(String[] args) throws Exception
    {
        Locale.setDefault(Locale.ROOT);
        String revision = args[0];
        int fork = Integer.parseInt(args[1]);
        int warmup = Integer.parseInt(args[2]);
        int operations = Integer.parseInt(args[3]);
        int samples = Integer.parseInt(args[4]);
        ModelEnergyBenchmark benchmark = new ModelEnergyBenchmark();
        ThreadMXBean bean = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        if (!bean.isThreadAllocatedMemorySupported()) throw new AssertionError("Allocation counter unavailable");
        bean.setThreadAllocatedMemoryEnabled(true);
        long thread = Thread.currentThread().getId();
        if (benchmark.batch(warmup) != warmup * 85L) throw new AssertionError("Warmup checksum mismatch");
        for (int sample = 1; sample <= samples; sample++)
        {
            GameItem[] before = benchmark.player.getInventory();
            long lookupsBefore = lookups;
            long bytesBefore = bean.getThreadAllocatedBytes(thread);
            long start = System.nanoTime();
            long checksum = benchmark.batch(operations);
            long nanos = System.nanoTime() - start;
            long bytes = bean.getThreadAllocatedBytes(thread) - bytesBefore;
            long slotLookups = lookups - lookupsBefore;
            long expectedLookups = revision.equals("056b0cf") ? operations * 28L : 0L;
            boolean replaced = before != benchmark.player.getInventory();
            if (checksum != 85L * operations || slotLookups != expectedLookups || replaced != (expectedLookups > 0))
            {
                throw new AssertionError("Unexpected state: " + checksum + ", " + slotLookups + ", " + replaced);
            }
            System.out.printf("RESULT,%s,%d,%d,%d,%d,%d,%d,%d%n",
                revision, fork, sample, operations, nanos, bytes, slotLookups, checksum);
        }
    }
}
