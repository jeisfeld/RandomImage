package de.jeisfeld.randomimage.util;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.provider.MediaStore;

import java.util.Collections;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import de.jeisfeld.randomimage.AndroidAppTest;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.shadows.ShadowContentResolver;
import org.robolectric.util.ReflectionHelpers;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
public class MediaStoreImageDiscoveryTest extends AndroidAppTest {
	private static final String FOLDER = "/storage/emulated/0/Pictures";
	private static final String IMAGE = FOLDER + "/photo.jpg";

	private final TestMediaProvider provider = new TestMediaProvider();

	@Before
	public void registerMediaProvider() {
		ShadowContentResolver.registerProviderInternal(MediaStore.AUTHORITY, provider);
	}

	@Before
	@After
	public void resetImageCache() {
		ReflectionHelpers.<Map<?, ?>>getStaticField(ImageUtil.class, "FOLDER_IMAGE_MAP").clear();
		ReflectionHelpers.<Map<?, ?>>getStaticField(ImageUtil.class, "FOLDER_RECURSIVE_MAP").clear();
		ReflectionHelpers.setStaticField(ImageUtil.class, "mLastParsingTimestamp", 0L);
	}

	@Test
	public void imageDiscoveryRecoversWhenStorageMountsAfterStartup() {
		provider.primaryAvailable = false;

		ImageUtil.init();

		assertTrue(ImageUtil.getImagesInFolder(FOLDER).isEmpty());

		provider.primaryAvailable = true;
		provider.allVolumesAvailable = true;
		assertEquals(Collections.singletonList(IMAGE), ImageUtil.getImagesInFolder(FOLDER));
	}

	@Test
	public void imageDiscoveryUsesPrimaryVolumeWhenAggregateQueryFails() {
		ImageUtil.init();

		assertEquals(Collections.singletonList(IMAGE), ImageUtil.getImagesInFolder(FOLDER));
	}

	@Test
	public void unavailableStorageKeepsPreviouslyDiscoveredImages() {
		ImageUtil.init();
		ReflectionHelpers.setStaticField(ImageUtil.class, "mLastParsingTimestamp",
				System.currentTimeMillis() - TimeUnit.MINUTES.toMillis(2));
		provider.primaryAvailable = false;

		ImageUtil.init();

		assertEquals(Collections.singletonList(IMAGE), ImageUtil.getImagesInFolder(FOLDER));
	}

	private static class TestMediaProvider extends ContentProvider {
		private boolean allVolumesAvailable;
		private boolean primaryAvailable = true;

		@Override
		public boolean onCreate() {
			return true;
		}

		@Override
		public Cursor query(final Uri uri, final String[] projection, final String selection,
							final String[] selectionArgs, final String sortOrder) {
			if (MediaStore.Images.Media.EXTERNAL_CONTENT_URI.equals(uri) && !allVolumesAvailable) {
				throw new IllegalArgumentException("Volume external not found");
			}
			if (MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY).equals(uri) && !primaryAvailable) {
				throw new IllegalArgumentException("Volume external_primary not found");
			}
			MatrixCursor cursor = new MatrixCursor(projection);
			cursor.addRow(new String[]{IMAGE});
			return cursor;
		}

		@Override
		public String getType(final Uri uri) {
			throw new UnsupportedOperationException();
		}

		@Override
		public Uri insert(final Uri uri, final ContentValues values) {
			throw new UnsupportedOperationException();
		}

		@Override
		public int delete(final Uri uri, final String selection, final String[] selectionArgs) {
			throw new UnsupportedOperationException();
		}

		@Override
		public int update(final Uri uri, final ContentValues values, final String selection, final String[] selectionArgs) {
			throw new UnsupportedOperationException();
		}
	}
}
