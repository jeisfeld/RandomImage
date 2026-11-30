package de.jeisfeld.randomimage;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.pm.ProviderInfo;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.List;

import de.jeisfeld.randomimage.util.ImageList;
import de.jeisfeld.randomimage.util.ImageRegistry;
import de.jeisfeld.randomimage.util.PreferenceUtil;
import de.jeisfeld.randomimagelib.R;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
public class ImageListBackupTest extends AndroidAppTest {
	private static final String AUTHORITY = "de.jeisfeld.randomimage.test.documents";

	@Test
	public void backsUpAndRestoresThroughTheSelectedDocumentTree() throws Exception {
		File photo = image("backup/original.png");
		File later = image("backup/added-later.png");
		ImageList list = createList("Trips", photo);
		ProviderInfo info = new ProviderInfo();
		info.authority = AUTHORITY;
		info.exported = true;
		info.grantUriPermissions = true;
		info.readPermission = "android.permission.MANAGE_DOCUMENTS";
		info.writePermission = info.readPermission;
		Robolectric.buildContentProvider(BackupDocumentsProvider.class).create(info);
		PreferenceUtil.setSharedPreferenceUri(R.string.key_backup_folder_uri,
				DocumentsContract.buildTreeDocumentUri(AUTHORITY, "root"));

		assertEquals("imageList Trips.txt", ImageRegistry.backupImageList("Trips"));
		assertTrue(list.addFile(later.getAbsolutePath()));
		assertTrue(list.update(false));
		list.waitUntilReady();

		assertTrue(ImageRegistry.restoreImageList("Trips"));
		ImageList restored = ImageRegistry.getCurrentImageList(false);
		restored.waitUntilReady();
		assertEquals(List.of(photo.getAbsolutePath()), restored.getAllImageFiles());
		assertTrue(later.isFile());
		assertFalse(ImageRegistry.restoreImageList("Unknown"));
	}

	@Test
	public void backupAndRestoreRequireASelectedDocumentTree() {
		createList("Trips");

		assertNull(ImageRegistry.backupImageList("Trips"));
		assertFalse(ImageRegistry.restoreImageList("Trips"));
	}

	/** One directory of test-owned files, exposed through the Android document contract. */
	public static class BackupDocumentsProvider extends ContentProvider {
		private File folder;

		@Override
		public boolean onCreate() {
			folder = new File(getContext().getFilesDir(), "backup-provider");
			return folder.mkdir();
		}

		@Override
		public Cursor query(final Uri uri, final String[] projection, final String selection,
							final String[] selectionArgs, final String sortOrder) {
			MatrixCursor cursor = new MatrixCursor(projection == null
					? new String[]{Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE}
					: projection);
			if ("children".equals(uri.getLastPathSegment())) {
				for (String child : folder.list()) {
					addDocument(cursor, child);
				}
			}
			else {
				addDocument(cursor, DocumentsContract.getDocumentId(uri));
			}
			return cursor;
		}

		@Override
		public Bundle call(final String method, final String arg, final Bundle extras) {
			if (!"android:createDocument".equals(method)) {
				throw new UnsupportedOperationException(method);
			}
			Uri parent = extras.getParcelable("uri", Uri.class);
			String name = extras.getString(Document.COLUMN_DISPLAY_NAME);
			Bundle result = new Bundle();
			result.putParcelable("uri", DocumentsContract.buildDocumentUriUsingTree(parent, name));
			return result;
		}

		@Override
		public ParcelFileDescriptor openFile(final Uri uri, final String mode) throws FileNotFoundException {
			String name = DocumentsContract.getDocumentId(uri);
			if (!name.equals(new File(name).getName()) || !name.endsWith(".txt")) {
				throw new FileNotFoundException(name);
			}
			return ParcelFileDescriptor.open(new File(folder, name), ParcelFileDescriptor.parseMode(mode));
		}

		@Override
		public String getType(final Uri uri) {
			return "text/plain";
		}

		@Override
		public Uri insert(final Uri uri, final ContentValues values) {
			throw new UnsupportedOperationException();
		}

		@Override
		public int update(final Uri uri, final ContentValues values, final String selection, final String[] args) {
			throw new UnsupportedOperationException();
		}

		@Override
		public int delete(final Uri uri, final String selection, final String[] args) {
			throw new UnsupportedOperationException();
		}

		private static void addDocument(final MatrixCursor cursor, final String id) {
			MatrixCursor.RowBuilder row = cursor.newRow();
			row.add(Document.COLUMN_DOCUMENT_ID, id);
			row.add(Document.COLUMN_DISPLAY_NAME, id);
			row.add(Document.COLUMN_MIME_TYPE, "root".equals(id) ? Document.MIME_TYPE_DIR : "text/plain");
		}
	}
}
