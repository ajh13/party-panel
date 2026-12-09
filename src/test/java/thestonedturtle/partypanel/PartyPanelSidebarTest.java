package thestonedturtle.partypanel;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.swing.SwingUtilities;
import org.junit.Test;
import thestonedturtle.partypanel.data.PartyPlayer;
import static org.junit.Assert.assertEquals;

public class PartyPanelSidebarTest
{
	@Test
	public void sidebarRebuildDrawsOnlyOtherMembers() throws Exception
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
		plugin.getPartyMembers().put(1L, namedPlayer("Local"));
		plugin.getPartyMembers().put(2L, namedPlayer("Zed"));
		plugin.getPartyMembers().put(3L, namedPlayer("Alice"));

		SwingUtilities.invokeAndWait(() ->
		{
			List<String> drawn = new ArrayList<>();
			PartyPanel panel = new PartyPanel(plugin)
			{
				@Override
				void drawPlayerPanel(PartyPlayer player)
				{
					drawn.add(player.getUsername());
				}
			};
			panel.renderSidebar();
			assertEquals(Arrays.asList("Alice", "Zed"), drawn);
		});
	}

	private static PartyPlayer namedPlayer(String name)
	{
		return new PartyPlayer()
		{
			@Override
			public String getUsername()
			{
				return name;
			}
		};
	}
}
