package de.jeisfeld.randomimage;

import android.Manifest;
import android.content.Context;
import android.os.Looper;
import android.preference.PreferenceFragment;
import android.preference.Preference;
import android.app.Activity;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.time.Duration;
import java.util.Base64;
import java.util.function.BooleanSupplier;

import de.jeisfeld.randomimage.util.ImageList;
import de.jeisfeld.randomimage.util.ImageRegistry;
import de.jeisfeld.randomimage.util.PreferenceUtil;
import org.junit.Before;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

@Config(sdk = 34, application = AndroidAppTest.TestApplication.class)
public abstract class AndroidAppTest {
	// A 160 × 80 PNG gives the viewer an image with a different aspect ratio than the screen.
	private static final String TEST_PNG =
			"iVBORw0KGgoAAAANSUhEUgAAAKAAAABQCAIAAAARP+ljAAAA1ElEQVR4nO3RAQkAIBDAwE9jHgMa1hQijIMLMNisfQib7wU8ZXCcwXEGxxkcZ3CcwXEGxxkcZ3CcwXEGxxkcZ3CcwXEGxxkcZ3CcwXEGxxkcZ3CcwXEGxxkcZ3CcwXEGxxkcZ3CcwXEGxxkcZ3CcwXEGxxkcZ3CcwXEGxxkcZ3CcwXEGxxkcZ3CcwXEGxxkcZ3CcwXEGxxkcZ3CcwXEGxxkcZ3CcwXEGxxkcZ3CcwXEGxxkcZ3CcwXEGxxkcZ3CcwXEGxxkcZ3CcwXEGxxkcZ3CcwXEX4UOHHNqOD3UAAAAASUVORK5CYII=";

	protected Context context;

	@Before
	public void initializeAppContext() {
		android.app.Application app = RuntimeEnvironment.getApplication();
		context = app;
		shadowOf(app).grantPermissions(Manifest.permission.READ_EXTERNAL_STORAGE,
				Manifest.permission.WRITE_EXTERNAL_STORAGE, Manifest.permission.READ_MEDIA_IMAGES,
				Manifest.permission.ACCESS_MEDIA_LOCATION, Manifest.permission.POST_NOTIFICATIONS);
		SettingsActivity.setDefaultSharedPreferences(context);
		// App globals can outlive an individual test in the same Robolectric sandbox.
		ReflectionHelpers.setStaticField(ImageRegistry.class, "mCurrentImageList", null);
		ImageRegistry.parseConfigFiles();
		PreferenceUtil.setAllHints(true);
	}

	public static class TestApplication extends android.app.Application {
		@Override
		protected void attachBaseContext(final Context base) {
			super.attachBaseContext(base);
			// Robolectric constructs manifest receivers before calling Application.onCreate().
			ReflectionHelpers.setStaticField(Application.class, "mContext", this);
		}
	}

	protected File image(final String path) throws IOException {
		File file = new File(context.getFilesDir(), path);
		Files.createDirectories(file.getParentFile().toPath());
		Files.write(file.toPath(), Base64.getDecoder().decode(TEST_PNG));
		return file;
	}

	protected ImageList createList(final String name, final File... files) {
		assertTrue(ImageRegistry.switchToImageList(name, ImageRegistry.CreationStyle.CREATE_EMPTY, false));
		ImageList list = ImageRegistry.getCurrentImageList(false);
		list.waitUntilReady();
		for (File file : files) {
			assertTrue(list.addFile(file.getAbsolutePath()));
		}
		assertTrue(list.update(false));
		list.waitUntilReady();
		return list;
	}

	protected static PreferenceFragment preferences(final Activity activity) {
		PreferenceFragment fragment = (PreferenceFragment) activity.getFragmentManager()
				.findFragmentById(android.R.id.content);
		assertNotNull(fragment);
		return fragment;
	}

	protected static Preference preference(final PreferenceFragment fragment, final int key) {
		Preference preference = fragment.findPreference(fragment.getString(key));
		assertNotNull(preference);
		return preference;
	}

	protected static void changePreference(final PreferenceFragment fragment, final int key, final Object value) {
		Preference preference = preference(fragment, key);
		assertTrue(preference.getOnPreferenceChangeListener().onPreferenceChange(preference, value));
	}

	protected static void awaitUi(final String condition, final BooleanSupplier check) throws InterruptedException {
		long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
		do {
			shadowOf(Looper.getMainLooper()).idle();
			if (check.getAsBoolean()) {
				return;
			}
			Thread.sleep(10);
		}
		while (System.nanoTime() < deadline);
		assertTrue(condition, check.getAsBoolean());
	}
}
