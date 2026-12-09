package thestonedturtle.partypanel;

import java.lang.reflect.Constructor;
import java.util.Collections;
import java.util.function.BooleanSupplier;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.party.PartyMember;
import net.runelite.client.ui.overlay.infobox.InfoBoxManager;
import org.junit.Test;
import thestonedturtle.partypanel.data.PartyPlayer;
import static org.junit.Assert.assertEquals;

public class PartyPanelSidebarTest
{
	@Test
	public void leavingMemberDoesNotRevealTheLocalCard() throws Exception
	{
		PartyPanelConfig config = new PartyPanelConfig()
		{
			@Override
			public void setPreviousPartyId(String id)
			{
			}
		};
		PartyPanelPlugin plugin = new PartyPanelPlugin()
		{
			@Override
			public boolean isLocalPlayer(long id)
			{
				return id == 1L;
			}

			@Override
			public boolean isInParty()
			{
				return true;
			}

			@Override
			public String getPartyPassphrase()
			{
				return "test-party";
			}

			@Override
			public PartyPanelConfig getConfig()
			{
				return config;
			}
		};
		plugin.spriteManager = deferredSprites();
		PartyPlayer local = player(1L);
		PartyPlayer leaving = player(2L);
		PartyPlayer remaining = player(3L);

		SwingUtilities.invokeAndWait(() ->
		{
			PartyPanel panel = new PartyPanel(plugin);
			plugin.getPartyMembers().put(2L, leaving);
			plugin.getPartyMembers().put(3L, remaining);
			panel.renderSidebar();
			assertEquals(2, panel.getPlayerPanelMap().size());

			// Ordinary local updates populate the model without adding a card.
			plugin.getPartyMembers().put(1L, local);
			plugin.getPartyMembers().remove(2L);
			panel.removePartyPlayer(leaving);
			assertEquals(Collections.singleton(3L), panel.getPlayerPanelMap().keySet());
		});
	}

	private static PartyPlayer player(long id) throws Exception
	{
		Constructor<PartyMember> constructor = PartyMember.class.getDeclaredConstructor(long.class);
		constructor.setAccessible(true);
		return new PartyPlayer(constructor.newInstance(id), null);
	}

	private static SpriteManager deferredSprites() throws Exception
	{
		// Card membership is visible before RuneLite's game-thread sprite requests complete.
		ClientThread clientThread = new ClientThread()
		{
			@Override
			public void invoke(BooleanSupplier request)
			{
			}
		};
		Constructor<SpriteManager> constructor = SpriteManager.class.getDeclaredConstructor(
			Client.class, ClientThread.class, InfoBoxManager.class);
		constructor.setAccessible(true);
		return constructor.newInstance(null, clientThread, null);
	}
}
