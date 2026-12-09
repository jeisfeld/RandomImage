package de.jeisfeld.randomimage.util;

import android.app.Activity;
import android.view.View;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * Window layout helpers for screens with a platform action bar.
 */
public final class WindowUtil {
	private WindowUtil() {
		// Utility class.
	}

	/**
	 * Keep controls clear of the insets remaining after the action bar has been laid out.
	 *
	 * @param activity the activity owning the content view
	 */
	public static void applyContentInsets(final Activity activity) {
		View content = activity.findViewById(android.R.id.content);
		ViewCompat.setOnApplyWindowInsetsListener(content, (view, insets) -> {
			Insets safeArea = insets.getInsets(
					WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
			view.setPadding(safeArea.left, safeArea.top, safeArea.right, safeArea.bottom);
			return WindowInsetsCompat.CONSUMED;
		});
	}
}
