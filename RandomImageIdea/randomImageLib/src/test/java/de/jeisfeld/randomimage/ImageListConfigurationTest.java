package de.jeisfeld.randomimage;

import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.widget.TextView;

import java.io.File;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import de.jeisfeld.randomimage.util.ImageList;
import de.jeisfeld.randomimage.util.ImageRegistry;
import de.jeisfeld.randomimage.util.ListElement.Type;
import de.jeisfeld.randomimage.util.StandardImageList;
import de.jeisfeld.randomimagelib.R;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.android.controller.ActivityController;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class ImageListConfigurationTest extends AndroidAppTest {
	@Test
	public void editedListReopensWithRecursiveFolderDeduplicationAndNestedWeight() throws Exception {
		File photo = image("trips/cover.png");
		File child = image("trips/hike/path.png");
		File nestedPhoto = image("favorites/favorite.png");
		File removed = image("unused.png");
		createList("Favorites", nestedPhoto);
		StandardImageList list = (StandardImageList) createList("Trips", photo, removed);
		String recursiveFolder = photo.getParent() + File.separator + "*";

		assertTrue(list.addFolder(recursiveFolder));
		assertFalse(list.addFolder(recursiveFolder));
		assertTrue(list.addNestedList("Favorites"));
		assertFalse(list.addNestedList("Trips"));
		assertTrue(list.remove(Type.FILE, removed.getAbsolutePath()));
		assertTrue(list.setCustomWeight(Type.NESTED_LIST, "Favorites", 0.4));
		list.waitUntilReady();

		assertTrue(ImageRegistry.switchToImageList("Favorites", ImageRegistry.CreationStyle.NONE, false));
		Intent intent = ConfigureImageListActivity.createIntent(context, "Trips", AppWidgetManager.INVALID_APPWIDGET_ID);
		try (ActivityController<ConfigureImageListActivity> controller =
					 Robolectric.buildActivity(ConfigureImageListActivity.class, intent).setup()) {
			ConfigureImageListActivity editor = controller.get();
			awaitUi("Editor loads the saved list", () -> editor.getGridView().getAdapter() != null);
			TextView title = editor.findViewById(R.id.textViewTitle);
			assertEquals("Trips", title.getText().toString());
			assertEquals(3, editor.getGridView().getAdapter().getCount());
			assertEquals("Favorites", editor.getGridView().getItemAtPosition(0));
			assertEquals(recursiveFolder, editor.getGridView().getItemAtPosition(1));
			StandardImageList reopened = (StandardImageList) ImageRegistry.getCurrentImageList(false);
			reopened.waitUntilReady();
			assertEquals(List.of(recursiveFolder), reopened.getElementNames(Type.FOLDER));
			assertEquals(List.of("Favorites"), reopened.getElementNames(Type.NESTED_LIST));
			assertEquals(0.4, reopened.getCustomNestedElementWeight(Type.NESTED_LIST, "Favorites"), 0.0);
			assertEquals(3, reopened.getAllImageFiles().size());
			assertEquals(Set.of(photo.getPath(), child.getPath(), nestedPhoto.getPath()),
					new HashSet<>(reopened.getAllImageFiles()));
		}
	}

	@Test
	public void backupRestoresSavedDefinitionAndLeavesImagesInPlace() throws Exception {
		File photo = image("backup/original.png");
		File extra = image("backup/added-later.png");
		ImageList list = createList("Backup", photo);
		String backupPath = ImageRegistry.backupImageList("Backup");
		assertTrue(backupPath != null && new File(backupPath).isFile());
		assertTrue(list.addFile(extra.getAbsolutePath()));
		assertTrue(list.update(false));
		list.waitUntilReady();

		assertTrue(ImageRegistry.restoreImageList("Backup"));
		ImageList restored = ImageRegistry.getCurrentImageList(false);
		restored.waitUntilReady();
		assertEquals(List.of(photo.getAbsolutePath()), restored.getAllImageFiles());
		assertTrue(photo.isFile());
		assertTrue(extra.isFile());
		assertFalse(ImageRegistry.restoreImageList("Nonexistent"));
	}
}
