package thestonedturtle.partypanel;

import net.runelite.client.party.messages.PartyData;
import thestonedturtle.partypanel.data.PartyPlayer;

// Copied to Dispatch.java for the draft and final revisions.
final class Dispatch
{
	static final boolean REBUILDS_INVENTORY = false;
	static void update(PartyPanel sidebar, PartyPlayer player, PartyData event)
	{
		sidebar.getOrCreatePlayerPanel(player).update(event);
	}
}
