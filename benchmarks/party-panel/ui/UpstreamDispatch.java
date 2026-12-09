package thestonedturtle.partypanel;

import net.runelite.client.party.messages.PartyData;
import thestonedturtle.partypanel.data.PartyPlayer;

// Copied to Dispatch.java only for the upstream revision.
final class Dispatch
{
	static final boolean REBUILDS_INVENTORY = true;
	static void update(PartyPanel sidebar, PartyPlayer player, PartyData event)
	{
		// Pure energy updates do not change the upstream banner snapshot.
		// drawPlayerPanel itself forces the flag to true for an existing member.
		sidebar.drawPlayerPanel(player, false);
	}
}
