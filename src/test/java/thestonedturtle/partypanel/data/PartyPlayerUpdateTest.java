package thestonedturtle.partypanel.data;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import net.runelite.api.Item;
import net.runelite.client.party.PartyMember;
import net.runelite.client.party.messages.PartyData;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

public class PartyPlayerUpdateTest
{
	@Test
	public void energyDeltaHydratesOnceAndPreservesUnrelatedState() throws Exception
	{
		// RuneLite's party service owns the package-private constructor and snapshot fields.
		Constructor<PartyMember> constructor = PartyMember.class.getDeclaredConstructor(long.class);
		constructor.setAccessible(true);
		PartyMember member = constructor.newInstance(7L);
		Field inv = PartyMember.class.getDeclaredField("inv");
		inv.setAccessible(true);
		inv.set(member, new Item[3]);
		Field runEnergy = PartyMember.class.getDeclaredField("runEnergy");
		runEnergy.setAccessible(true);
		runEnergy.setInt(member, 80);
		PartyData energy = new PartyData();
		energy.setRunEnergy(80);

		PartyPlayer player = new PartyPlayer();
		player.updateMemberInfo(member, null, energy);
		GameItem[] inventory = player.getInventory();
		assertEquals(3, inventory.length);

		GameItem ammo = new GameItem(882, 10, "Bronze arrow", true);
		player.getQuiver().setQuiverAmmo(ammo);
		runEnergy.setInt(member, 70);
		energy.setRunEnergy(70);
		player.updateMemberInfo(member, null, energy);
		assertEquals(70, player.getStats().getRunEnergy());
		assertSame(inventory, player.getInventory());
		assertSame(ammo, player.getQuiver().getQuiverAmmo());

		PartyData emptyQuiver = new PartyData();
		emptyQuiver.setQuiver(new int[0]);
		player.updateMemberInfo(member, null, emptyQuiver);
		assertNull(player.getQuiver().getQuiverAmmo());
	}
}
