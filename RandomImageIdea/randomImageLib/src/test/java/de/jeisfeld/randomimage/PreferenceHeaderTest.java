package de.jeisfeld.randomimage;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.preference.PreferenceActivity;
import android.preference.PreferenceActivity.Header;
import android.preference.PreferenceFragment;

import java.util.ArrayList;
import java.util.List;

import de.jeisfeld.randomimage.notifications.NotificationConfigurationFragment;
import de.jeisfeld.randomimage.notifications.NotificationSettingsActivity;
import de.jeisfeld.randomimage.util.PreferenceUtil;
import de.jeisfeld.randomimage.widgets.ImageWidget;
import de.jeisfeld.randomimage.widgets.ImageWidgetConfigurationFragment;
import de.jeisfeld.randomimage.widgets.MiniWidget;
import de.jeisfeld.randomimage.widgets.MiniWidgetConfigurationFragment;
import de.jeisfeld.randomimage.widgets.StackedImageWidget;
import de.jeisfeld.randomimage.widgets.StackedImageWidgetConfigurationFragment;
import de.jeisfeld.randomimage.widgets.WidgetSettingsActivity;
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
public class PreferenceHeaderTest extends AndroidAppTest {
	@Test
	public void notificationHeaderOpensConfiguration() {
		createList("Trips");
		try (ActivityController<NotificationSettingsActivity> controller =
					 Robolectric.buildActivity(NotificationSettingsActivity.class).setup()) {
			NotificationSettingsActivity activity = controller.get();
			List<Header> headers = new ArrayList<>();
			activity.onBuildHeaders(headers);
			assertEquals(1, headers.size());

			Header header = headers.get(0);
			openHeader(activity, header, NotificationConfigurationFragment.class);
			assertEquals("Trips", PreferenceUtil.getIndexedSharedPreferenceString(
					R.string.key_notification_list_name, (int) header.id));
		}
	}

	@Test
	public void widgetHeadersOpenTheirOwnConfiguration() {
		createList("Trips");
		bindWidget(11, MiniWidget.class);
		bindWidget(12, ImageWidget.class);
		bindWidget(13, StackedImageWidget.class);

		try (ActivityController<WidgetSettingsActivity> controller =
					 Robolectric.buildActivity(WidgetSettingsActivity.class).setup()) {
			WidgetSettingsActivity activity = controller.get();
			List<Header> headers = new ArrayList<>();
			activity.onBuildHeaders(headers);

			assertEquals(3, headers.size());
			openHeader(activity, findHeader(headers, 11), MiniWidgetConfigurationFragment.class);
			openHeader(activity, findHeader(headers, 12), ImageWidgetConfigurationFragment.class);
			openHeader(activity, findHeader(headers, 13), StackedImageWidgetConfigurationFragment.class);
		}
	}

	private void bindWidget(final int id, final Class<?> provider) {
		AppWidgetProviderInfo info = new AppWidgetProviderInfo();
		info.provider = new ComponentName(context, provider);
		shadowOf(AppWidgetManager.getInstance(context)).addBoundWidget(id, info);
		PreferenceUtil.setIndexedSharedPreferenceString(R.string.key_widget_list_name, id, "Trips");
	}

	private static Header findHeader(final List<Header> headers, final int id) {
		return headers.stream().filter(header -> header.id == id).findFirst().orElseThrow();
	}

	private static void openHeader(final PreferenceActivity activity, final Header header,
								   final Class<? extends PreferenceFragment> expected) {
		activity.switchToHeader(header);
		activity.getFragmentManager().executePendingTransactions();

		assertTrue(activity.getFragmentManager().getFragments().stream()
				.anyMatch(fragment -> expected.isInstance(fragment) && fragment.isAdded()));
	}
}
