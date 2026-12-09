package de.jeisfeld.randomimage;

import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.os.Looper;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.WindowManager;

import java.io.File;
import java.time.Duration;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import de.jeisfeld.randomimage.util.PreferenceUtil;
import de.jeisfeld.randomimage.view.PinchImageView;
import de.jeisfeld.randomimagelib.R;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.GraphicsMode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DisplayRandomImageActivityTest extends AndroidAppTest {
	@Test
	public void configuredBackgroundFillsSpaceAroundFittedImageAndTapAdvancesCycle() throws Exception {
		File first = image("trips/a.png");
		File second = image("trips/b.png");
		createList("Trips", first, second);
		PreferenceUtil.setSharedPreferenceBoolean(R.string.key_pref_detail_change_with_tap, true);

		try (ActivityController<DisplayRandomImageActivity> controller = openViewer(first)) {
			DisplayRandomImageActivity viewer = controller.get();
			PinchImageView imageView = loadedImage(viewer);
			assertEquals(first.getAbsolutePath(), imageView.getPathName());
			assertEquals(Color.WHITE, ((ColorDrawable) imageView.getBackground()).getColor());
			View content = viewer.findViewById(android.R.id.content);
			assertEquals(Color.WHITE, ((ColorDrawable) content.getBackground()).getColor());
			assertTrue("Fitted image leaves room for the background",
					imageView.getDrawable().getIntrinsicHeight() * scale(imageView) < imageView.getHeight());

			long down = SystemClock.uptimeMillis();
			touch(imageView, down, MotionEvent.ACTION_DOWN, 260);
			touch(imageView, down, MotionEvent.ACTION_UP, 260);
			awaitUi("Tap shows the next file in the sorted cycle", () ->
					second.getAbsolutePath().equals(currentImage(viewer).getPathName()));
		}
	}

	@Test
	public void photoFillsTheWindowWithSystemBarsHiddenAndShown() throws Exception {
		File first = image("trips/a.png");
		createList("Trips", first);
		PreferenceUtil.setSharedPreferenceBoolean(R.string.key_pref_detail_change_with_tap, false);

		try (ActivityController<DisplayRandomImageActivity> controller = openViewer(first)) {
			DisplayRandomImageActivity viewer = controller.get();
			View content = viewer.findViewById(android.R.id.content);
			PinchImageView imageView = loadedImage(viewer);
			assertEquals(WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS,
					viewer.getWindow().getAttributes().layoutInDisplayCutoutMode);
			Insets statusBar = Insets.of(0, 24, 0, 0);
			Insets navigationBar = Insets.of(0, 0, 32, 0);
			WindowInsetsCompat.Builder insets = new WindowInsetsCompat.Builder()
					.setInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars(), statusBar)
					.setInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars(), navigationBar)
					.setInsets(WindowInsetsCompat.Type.displayCutout(), Insets.of(18, 0, 0, 0))
					.setInsetsIgnoringVisibility(WindowInsetsCompat.Type.displayCutout(), Insets.of(18, 0, 0, 0));
			ViewCompat.dispatchApplyWindowInsets(content, insets.build());
			assertPhotoFillsContent(content, imageView);
			float originalScale = scale(imageView);

			long down = SystemClock.uptimeMillis();
			touch(imageView, down, MotionEvent.ACTION_DOWN, 160);
			touch(imageView, down, MotionEvent.ACTION_UP, 160);
			ViewCompat.dispatchApplyWindowInsets(content, insets
					.setInsets(WindowInsetsCompat.Type.statusBars(), statusBar)
					.setInsets(WindowInsetsCompat.Type.navigationBars(), navigationBar)
					.setVisible(WindowInsetsCompat.Type.systemBars(), true)
					.build());
			assertPhotoFillsContent(content, imageView);
			assertEquals(originalScale, scale(imageView), 0f);
		}
	}

	private static void assertPhotoFillsContent(final View content, final PinchImageView image) {
		int width = 320;
		int height = 480;
		content.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
				View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
		content.layout(0, 0, width, height);
		Rect photoBounds = new Rect();
		image.getHitRect(photoBounds);
		assertEquals(new Rect(0, 0, width, height), photoBounds);
	}

	@Test
	public void twoFingerPinchIncreasesTheImageScale() throws Exception {
		File first = image("trips/a.png");
		createList("Trips", first);

		try (ActivityController<DisplayRandomImageActivity> controller = openViewer(first)) {
			PinchImageView imageView = loadedImage(controller.get());
			float originalScale = scale(imageView);
			long down = SystemClock.uptimeMillis();
			touch(imageView, down, MotionEvent.ACTION_DOWN, 130);
			touch(imageView, down, MotionEvent.ACTION_POINTER_DOWN | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), 130, 190);
			touch(imageView, down, MotionEvent.ACTION_MOVE, 100, 220);
			touch(imageView, down, MotionEvent.ACTION_MOVE, 65, 255);
			touch(imageView, down, MotionEvent.ACTION_MOVE, 35, 285);
			assertTrue("Spreading two pointers zooms the image", scale(imageView) > originalScale);
			touch(imageView, down, MotionEvent.ACTION_CANCEL, 35, 285);
		}
	}

	@Test
	public void longPressOpensImageDetailsMenuForTheDisplayedPhoto() throws Exception {
		File first = image("trips/a.png");
		createList("Trips", first);

		try (ActivityController<DisplayRandomImageActivity> controller = openViewer(first)) {
			DisplayRandomImageActivity viewer = controller.get();
			PinchImageView imageView = loadedImage(viewer);
			long down = SystemClock.uptimeMillis();
			touch(imageView, down, MotionEvent.ACTION_DOWN, 160);
			shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ViewConfiguration.getLongPressTimeout() + 50L));

			Intent menu = shadowOf(viewer).getNextStartedActivity();
			assertNotNull(menu);
			assertEquals(new ComponentName(context, DisplayImageDetailsActivity.class), menu.getComponent());
			assertEquals(first.getAbsolutePath(), menu.getStringExtra(DisplayRandomImageActivity.STRING_EXTRA_FILENAME));
			touch(imageView, down, MotionEvent.ACTION_CANCEL, 160);

			try (ActivityController<DisplayImageDetailsActivity> details =
						 Robolectric.buildActivity(DisplayImageDetailsActivity.class, menu).setup()) {
				View editList = details.get().findViewById(R.id.buttonEditList);
				assertEquals(View.VISIBLE, editList.getVisibility());
				assertTrue(editList.performClick());
				Intent edit = shadowOf(details.get()).getNextStartedActivity();
				assertNotNull(edit);
				assertEquals(new ComponentName(context, ConfigureImageListActivity.class), edit.getComponent());
			}
		}
	}

	private ActivityController<DisplayRandomImageActivity> openViewer(final File first) {
		PreferenceUtil.setSharedPreferenceString(R.string.key_pref_detail_scale_type, "0");
		PreferenceUtil.setSharedPreferenceString(R.string.key_pref_detail_background, "1");
		PreferenceUtil.setSharedPreferenceString(R.string.key_pref_detail_flip_behavior, "5");
		Intent intent = DisplayRandomImageActivity.createIntent(context, "Trips", first.getAbsolutePath(), false, null, null);
		return Robolectric.buildActivity(DisplayRandomImageActivity.class, intent).setup();
	}

	private static PinchImageView currentImage(final DisplayRandomImageActivity viewer) {
		ViewGroup content = viewer.findViewById(android.R.id.content);
		return (PinchImageView) content.getChildAt(0);
	}

	private static PinchImageView loadedImage(final DisplayRandomImageActivity viewer) throws InterruptedException {
		PinchImageView image = currentImage(viewer);
		assertNotNull(image);
		image.layout(0, 0, 320, 480);
		awaitUi("Viewer loaded the PNG", () -> image.getDrawable() != null);
		return image;
	}

	private static float scale(final PinchImageView imageView) {
		float[] values = new float[9];
		imageView.getImageMatrix().getValues(values);
		return values[Matrix.MSCALE_X];
	}

	private static void touch(final PinchImageView view, final long down, final int action, final float... xPositions) {
		MotionEvent.PointerProperties[] pointers = new MotionEvent.PointerProperties[xPositions.length];
		MotionEvent.PointerCoords[] coordinates = new MotionEvent.PointerCoords[xPositions.length];
		for (int i = 0; i < xPositions.length; i++) {
			pointers[i] = new MotionEvent.PointerProperties();
			pointers[i].id = i;
			pointers[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
			coordinates[i] = new MotionEvent.PointerCoords();
			coordinates[i].x = xPositions[i];
			coordinates[i].y = 240;
			coordinates[i].pressure = 1;
			coordinates[i].size = 1;
		}
		shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16));
		MotionEvent event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, pointers.length, pointers,
				coordinates, 0, 0, 1, 1, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0);
		try {
			view.dispatchTouchEvent(event);
		}
		finally {
			event.recycle();
		}
	}
}
