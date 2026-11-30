package de.jeisfeld.randomimage;

import android.content.Intent;
import android.preference.PreferenceFragment;

import de.jeisfeld.randomimage.notifications.NotificationConfigurationActivity;
import de.jeisfeld.randomimage.notifications.NotificationConfigurationFragment;
import de.jeisfeld.randomimage.notifications.NotificationSettingsActivity;
import de.jeisfeld.randomimage.util.PreferenceUtil;
import de.jeisfeld.randomimagelib.R;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
public class NotificationConfigurationTest extends AndroidAppTest {
	@Test
	public void savesNotificationScheduleAndEnablesViewerOverrides() {
		int id = 4;
		createList("Trips");
		Intent intent = new Intent(context, NotificationConfigurationActivity.class)
				.putExtra(NotificationConfigurationFragment.STRING_NOTIFICATION_ID, id);

		try (ActivityController<NotificationConfigurationActivity> controller =
					 Robolectric.buildActivity(NotificationConfigurationActivity.class, intent).setup()) {
			NotificationConfigurationActivity activity = controller.get();
			assertTrue(NotificationSettingsActivity.getNotificationIds().contains(id));
			assertEquals("Trips", PreferenceUtil.getIndexedSharedPreferenceString(R.string.key_notification_list_name, id));

			PreferenceFragment fragment = preferences(activity);
			assertFalse(preference(fragment, R.string.key_notification_detail_background).isEnabled());
			changePreference(fragment, R.string.key_notification_detail_use_default, false);
			assertTrue(preference(fragment, R.string.key_notification_detail_background).isEnabled());

			changePreference(fragment, R.string.key_notification_timer_duration, "3600");
			changePreference(fragment, R.string.key_notification_daily_start_time, "08:00");
			changePreference(fragment, R.string.key_notification_daily_end_time, "20:00");
			assertEquals(3600L, PreferenceUtil.getIndexedSharedPreferenceLong(R.string.key_notification_timer_duration, id, -1));
			assertEquals("08:00", PreferenceUtil.getIndexedSharedPreferenceString(R.string.key_notification_daily_start_time, id));
			assertEquals("20:00", PreferenceUtil.getIndexedSharedPreferenceString(R.string.key_notification_daily_end_time, id));
		}
	}
}
