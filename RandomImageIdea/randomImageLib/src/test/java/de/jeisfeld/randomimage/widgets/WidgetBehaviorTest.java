package de.jeisfeld.randomimage.widgets;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ListView;
import android.widget.RemoteViewsService.RemoteViewsFactory;
import android.widget.StackView;
import android.widget.TextView;

import java.io.File;
import java.util.HashSet;
import java.util.Set;

import de.jeisfeld.randomimage.AndroidAppTest;
import de.jeisfeld.randomimage.DisplayRandomImageActivity;
import de.jeisfeld.randomimage.util.PreferenceUtil;
import de.jeisfeld.randomimagelib.R;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.shadows.ShadowAppWidgetManager;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
public class WidgetBehaviorTest extends AndroidAppTest {
	@Test
	public void miniWidgetShowsConfiguredLabelAndLaunchesItsImageList() {
		AppWidgetManager manager = AppWidgetManager.getInstance(context);
		ShadowAppWidgetManager host = shadowOf(manager);
		host.setAlwaysRecreateViewsDuringUpdate(true);
		int id = host.createWidget(AppWidgetProvider.class, R.layout.widget_mini);
		PreferenceUtil.setIndexedSharedPreferenceString(R.string.key_widget_list_name, id, "Trips");
		PreferenceUtil.setIndexedSharedPreferenceString(R.string.key_widget_display_name, id, "Trip shortcut");
		new MiniWidget().onUpdateWidget(context, manager, id, GenericWidget.UpdateType.BUTTONS_BACKGROUND);

		View widget = host.getViewFor(id);
		TextView label = widget.findViewById(R.id.textViewWidget);
		assertEquals("Trip shortcut", label.getText().toString());
		assertTrue(widget.findViewById(R.id.layoutWidget).performClick());
		Intent launch = shadowOf(RuntimeEnvironment.getApplication()).getNextStartedActivity();
		assertNotNull(launch);
		assertEquals(new ComponentName(context, DisplayRandomImageActivity.class), launch.getComponent());
		assertEquals("Trips", launch.getStringExtra("de.jeisfeld.randomimage.LISTNAME"));
	}

	@Test
	public void frameButtonsOpenSettingsAndRefreshToAnotherImage() throws Exception {
		File oldImage = image("previous.png");
		File newImage = image("trips/next.png");
		createList("Trips", newImage);
		AppWidgetManager manager = AppWidgetManager.getInstance(context);
		ShadowAppWidgetManager host = shadowOf(manager);
		host.setAlwaysRecreateViewsDuringUpdate(true);
		int id = host.createWidget(AppWidgetProvider.class, R.layout.widget_image_inside_top_buttons);
		PreferenceUtil.setIndexedSharedPreferenceString(R.string.key_widget_list_name, id, "Trips");
		PreferenceUtil.setIndexedSharedPreferenceString(R.string.key_widget_current_file_name, id, oldImage.getAbsolutePath());
		PreferenceUtil.setIndexedSharedPreferenceInt(R.string.key_widget_button_style, id, 1);
		Bundle dimensions = new Bundle();
		dimensions.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 200);
		dimensions.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 120);
		manager.updateAppWidgetOptions(id, dimensions);
		new ImageWidget().onUpdateWidget(context, manager, id, GenericWidget.UpdateType.SCALING);

		View widget = host.getViewFor(id);
		assertSettingsButton(widget, id, ImageWidgetConfigurationActivity.class);
		assertNextButton(widget, id, ImageWidget.class);
		awaitUi("Right button refreshes the frame", () -> {
			View updated = host.getViewFor(id);
			View displayedImage = updated.findViewById(R.id.imageViewWidget);
			return updated != widget && displayedImage != null && displayedImage.hasOnClickListeners()
					&& newImage.getAbsolutePath().equals(
							PreferenceUtil.getIndexedSharedPreferenceString(R.string.key_widget_current_file_name, id));
		});
		assertTrue(host.getViewFor(id).findViewById(R.id.imageViewWidget).performClick());
		Intent launch = shadowOf(RuntimeEnvironment.getApplication()).getNextStartedActivity();
		assertEquals(new ComponentName(context, DisplayRandomImageActivity.class), launch.getComponent());
		assertEquals(newImage.getAbsolutePath(), launch.getStringExtra(DisplayRandomImageActivity.STRING_EXTRA_FILENAME));
	}

	@Test
	public void deckSupportsStackAndListAndBothSideButtons() throws Exception {
		File first = image("trips/first.png");
		File second = image("trips/second.png");
		createList("Trips", first, second);
		AppWidgetManager manager = AppWidgetManager.getInstance(context);
		ShadowAppWidgetManager host = shadowOf(manager);
		host.setAlwaysRecreateViewsDuringUpdate(true);
		int id = host.createWidget(AppWidgetProvider.class, R.layout.widget_stacked_image_top_buttons);
		PreferenceUtil.setIndexedSharedPreferenceString(R.string.key_widget_list_name, id, "Trips");
		PreferenceUtil.setIndexedSharedPreferenceInt(R.string.key_widget_button_style, id, 1);
		StackedImageWidget provider = new StackedImageWidget();
		provider.onUpdateWidget(context, manager, id, GenericWidget.UpdateType.BUTTONS_BACKGROUND);
		assertTrue(host.getViewFor(id).findViewById(R.id.stackViewWidget) instanceof StackView);

		PreferenceUtil.setIndexedSharedPreferenceBoolean(R.string.key_widget_view_as_list, id, true);
		provider.onUpdateWidget(context, manager, id, GenericWidget.UpdateType.BUTTONS_BACKGROUND);
		View widget = host.getViewFor(id);
		assertTrue(widget.findViewById(R.id.stackViewWidget) instanceof ListView);
		assertSettingsButton(widget, id, StackedImageWidgetConfigurationActivity.class);
		PreferenceUtil.setIndexedSharedPreferenceBoolean(R.string.key_widget_requires_update, id, false);
		assertNextButton(widget, id, StackedImageWidget.class);
		awaitUi("Right button marks the deck collection for refresh",
				() -> PreferenceUtil.getIndexedSharedPreferenceBoolean(R.string.key_widget_requires_update, id, false));

		PreferenceUtil.setIndexedSharedPreferenceBoolean(R.string.key_widget_show_cyclically, id, true);
		Intent serviceIntent = new Intent(context, StackedImageWidgetService.class)
				.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
				.putExtra(StackedImageWidget.STRING_EXTRA_LISTNAME, "Trips");
		StackedImageWidgetService service = Robolectric.setupService(StackedImageWidgetService.class);
		RemoteViewsFactory items = service.onGetViewFactory(serviceIntent);
		try {
			items.onDataSetChanged();
			assertEquals(2, items.getCount());
			assertEquals(Set.of(first.getAbsolutePath(), second.getAbsolutePath()), new HashSet<>(
					PreferenceUtil.getIndexedSharedPreferenceStringList(R.string.key_widget_current_list_of_file_names, id)));
			assertNotNull(items.getViewAt(0));
		}
		finally {
			items.onDestroy();
			service.onDestroy();
		}
	}

	private void assertSettingsButton(final View widget, final int id, final Class<?> configurationActivity) {
		View button = widget.findViewById(R.id.buttonSettings);
		assertEquals(Gravity.LEFT, horizontalGravity(button));
		assertTrue(button.performClick());
		Intent intent = shadowOf(RuntimeEnvironment.getApplication()).getNextStartedActivity();
		assertNotNull(intent);
		assertEquals(new ComponentName(context, configurationActivity), intent.getComponent());
		assertEquals(id, intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1));
		assertTrue(intent.getBooleanExtra(GenericWidgetConfigurationActivity.EXTRA_RECONFIGURE_WIDGET, false));
	}

	private void assertNextButton(final View widget, final int id, final Class<?> receiver) {
		View button = widget.findViewById(R.id.buttonNextImage);
		assertEquals(Gravity.RIGHT, horizontalGravity(button));
		// Robolectric also delivers this explicit broadcast to other widgets with the same intent filter.
		var app = shadowOf(RuntimeEnvironment.getApplication());
		for (var registration : app.getRegisteredReceivers()) {
			var registeredReceiver = registration.getBroadcastReceiver();
			if (registeredReceiver instanceof GenericWidget && !receiver.isInstance(registeredReceiver)) {
				registration.getContext().unregisterReceiver(registeredReceiver);
			}
		}
		assertTrue(button.performClick());
		Intent update = app.getBroadcastIntents().stream()
				.filter(intent -> new ComponentName(context, receiver).equals(intent.getComponent()))
				.filter(intent -> GenericWidget.UpdateType.NEW_IMAGE_BY_USER.equals(
						intent.getSerializableExtra(GenericWidget.EXTRA_UPDATE_TYPE)))
				.findFirst().orElseThrow();
		assertEquals(AppWidgetManager.ACTION_APPWIDGET_UPDATE, update.getAction());
		assertArrayEquals(new int[]{id}, update.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS));
	}

	private static int horizontalGravity(final View button) {
		return ((FrameLayout.LayoutParams) button.getLayoutParams()).gravity & Gravity.HORIZONTAL_GRAVITY_MASK;
	}
}
