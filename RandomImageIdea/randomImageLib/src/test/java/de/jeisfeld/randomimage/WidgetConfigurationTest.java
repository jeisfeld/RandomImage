package de.jeisfeld.randomimage;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.preference.PreferenceFragment;

import de.jeisfeld.randomimage.util.PreferenceUtil;
import de.jeisfeld.randomimage.widgets.GenericWidgetConfigurationActivity;
import de.jeisfeld.randomimage.widgets.ImageWidgetConfigurationActivity;
import de.jeisfeld.randomimage.widgets.MiniWidgetConfigurationActivity;
import de.jeisfeld.randomimage.widgets.StackedImageWidgetConfigurationActivity;
import de.jeisfeld.randomimagelib.R;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
public class WidgetConfigurationTest extends AndroidAppTest {
	private static final int WIDGET_ID = 17;

	@Test
	public void miniWidgetStoresItsListNameAndDisplayName() {
		createList("Trips");
		try (ActivityController<MiniWidgetConfigurationActivity> controller = open(MiniWidgetConfigurationActivity.class)) {
			PreferenceFragment fragment = assertCreated(controller.get());
			changePreference(fragment, R.string.key_widget_display_name, "Trip shortcut");

			assertEquals("Trip shortcut",
					PreferenceUtil.getIndexedSharedPreferenceString(R.string.key_widget_display_name, WIDGET_ID));
		}
	}

	@Test
	public void frameStoresItsListAndRefreshInterval() {
		createList("Trips");
		try (ActivityController<ImageWidgetConfigurationActivity> controller = open(ImageWidgetConfigurationActivity.class)) {
			PreferenceFragment fragment = assertCreated(controller.get());
			changePreference(fragment, R.string.key_widget_timer_duration, "3600");

			assertEquals(3600L, PreferenceUtil.getIndexedSharedPreferenceLong(R.string.key_widget_timer_duration, WIDGET_ID, -1));
		}
	}

	@Test
	public void deckStoresItsListAndCollectionOptions() {
		createList("Trips");
		try (ActivityController<StackedImageWidgetConfigurationActivity> controller = open(StackedImageWidgetConfigurationActivity.class)) {
			PreferenceFragment fragment = assertCreated(controller.get());
			changePreference(fragment, R.string.key_widget_view_as_list, true);
			changePreference(fragment, R.string.key_widget_show_cyclically, true);

			assertTrue(PreferenceUtil.getIndexedSharedPreferenceBoolean(R.string.key_widget_view_as_list, WIDGET_ID, false));
			assertTrue(PreferenceUtil.getIndexedSharedPreferenceBoolean(R.string.key_widget_show_cyclically, WIDGET_ID, false));
		}
	}

	private <T extends GenericWidgetConfigurationActivity> ActivityController<T> open(final Class<T> activity) {
		Intent intent = new Intent(context, activity).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, WIDGET_ID);
		return Robolectric.buildActivity(activity, intent).setup();
	}

	private static PreferenceFragment assertCreated(final Activity activity) {
		assertEquals(Activity.RESULT_OK, shadowOf(activity).getResultCode());
		assertEquals(WIDGET_ID, shadowOf(activity).getResultIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1));
		assertEquals("Trips", PreferenceUtil.getIndexedSharedPreferenceString(R.string.key_widget_list_name, WIDGET_ID));
		return preferences(activity);
	}
}
