package de.jeisfeld.randomimage.util;

import java.util.regex.Matcher;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class ListElementTest {
	@Test
	public void recognizesIndexedFolderAndItsWeightProperty() {
		Matcher entry = ListElement.Type.FOLDER.getElementPattern().matcher("folder[12]");
		Matcher property = ListElement.Type.FOLDER.getPropertyPattern().matcher("folder.weight[12]");

		assertTrue(entry.matches());
		assertTrue(property.matches());
		assertEquals("12", entry.group(1));
		assertEquals("weight", property.group(1));
		assertEquals(entry.group(1), property.group(2));
	}

	@Test
	public void recognizesIndexedNestedListAndItsWeightProperty() {
		Matcher entry = ListElement.Type.NESTED_LIST.getElementPattern().matcher("nestedList[3]");
		Matcher property = ListElement.Type.NESTED_LIST.getPropertyPattern().matcher("nestedList.weight[3]");

		assertTrue(entry.matches());
		assertTrue(property.matches());
		assertEquals("3", entry.group(1));
		assertEquals("weight", property.group(1));
		assertEquals(entry.group(1), property.group(2));
	}

	@Test
	public void elementIdentityUsesTypeAndNameButIgnoresWeight() {
		ListElement folder = new ListElement(ListElement.Type.FOLDER, "Trips");
		ListElement weightedFolder = new ListElement(ListElement.Type.FOLDER, "Trips");
		weightedFolder.getProperties().setProperty("weight", "0.5");

		assertEquals(folder, weightedFolder);
		assertEquals(folder.hashCode(), weightedFolder.hashCode());
		assertNotEquals(folder, new ListElement(ListElement.Type.NESTED_LIST, "Trips"));
		assertNotEquals(folder, new ListElement(ListElement.Type.FOLDER, "Family"));
	}
}
