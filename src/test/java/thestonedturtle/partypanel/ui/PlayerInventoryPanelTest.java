package thestonedturtle.partypanel.ui;

import java.awt.Component;
import javax.swing.SwingUtilities;
import org.junit.Test;
import thestonedturtle.partypanel.data.GameItem;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

public class PlayerInventoryPanelTest
{
	@Test
	public void shortAndFullInventoriesReuseAllSlots() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			GameItem[] empty = new GameItem[0];
			PlayerInventoryPanel panel = new PlayerInventoryPanel(empty, empty, null);
			Component[] slots = panel.getComponents();
			assertEquals(28, slots.length);
			panel.updateInventory(new GameItem[28], empty);
			assertArrayEquals(slots, panel.getComponents());
			panel.updateInventory(empty, empty);
			assertArrayEquals(slots, panel.getComponents());
		});
	}
}
