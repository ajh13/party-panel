package thestonedturtle.partypanel.ui;

import java.util.Arrays;
import javax.swing.JButton;
import javax.swing.SwingUtilities;
import org.junit.Test;
import thestonedturtle.partypanel.PartyPanelConfig;
import thestonedturtle.partypanel.PartyPanelPlugin;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ControlsPanelTest
{
	@Test
	public void rejoinIsAvailableOnlyWithAPreviousParty() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			TestPlugin plugin = new TestPlugin();
			ControlsPanel panel = new ControlsPanel(plugin);
			JButton rejoin = Arrays.stream(panel.getComponents())
				.filter(JButton.class::isInstance)
				.map(JButton.class::cast)
				.filter(button -> "Join previous party".equals(button.getText()))
				.findFirst().get();

			assertFalse(rejoin.isVisible());
			plugin.getConfig().setPreviousPartyId("old-party");
			panel.updateControls();
			assertTrue(rejoin.isVisible());
			rejoin.doClick(0);
			assertEquals("old-party", plugin.joined);
			panel.updateControls();
			assertFalse(rejoin.isVisible());
		});
	}

	private static class TestPlugin extends PartyPanelPlugin
	{
		private String joined;
		private final PartyPanelConfig config = new PartyPanelConfig()
		{
			private String previous = "";

			@Override
			public String previousPartyId()
			{
				return previous;
			}

			@Override
			public void setPreviousPartyId(String id)
			{
				previous = id;
			}
		};

		@Override
		public PartyPanelConfig getConfig()
		{
			return config;
		}

		@Override
		public boolean isInParty()
		{
			return joined != null;
		}

		@Override
		public void changeParty(String passphrase)
		{
			joined = passphrase;
		}
	}
}
