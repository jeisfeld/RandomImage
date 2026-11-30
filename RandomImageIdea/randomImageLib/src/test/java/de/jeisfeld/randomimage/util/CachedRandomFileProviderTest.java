package de.jeisfeld.randomimage.util;

import android.os.Parcel;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Queue;
import java.util.Set;

import de.jeisfeld.randomimage.DisplayRandomImageActivity.FlipType;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE)
public class CachedRandomFileProviderTest {
	@Test
	public void sortedCycleStartsAtSelectedImageAndWrapsInBothDirections() {
		List<String> files = List.of("c.jpg", "a.jpg", "b.jpg");
		CachedRandomFileProvider provider = new CachedRandomFileProvider(
				new FixedFileProvider(files), "b.jpg", FlipType.CYCLICAL_SORTED, null);

		assertEquals("b.jpg", provider.getCurrentFileName());
		provider.goBackward();
		assertEquals("a.jpg", provider.getCurrentFileName());
		provider.goBackward();
		assertEquals("c.jpg", provider.getCurrentFileName());
		provider.goForward();
		assertEquals("a.jpg", provider.getCurrentFileName());
	}

	@Test
	public void shuffledCycleVisitsEveryImageBeforeWrapping() {
		List<String> files = List.of("a.jpg", "b.jpg", "c.jpg", "d.jpg");
		CachedRandomFileProvider provider = new CachedRandomFileProvider(
				new FixedFileProvider(files), null, FlipType.CYCLICAL, null);

		String first = provider.getCurrentFileName();
		Set<String> visited = new HashSet<>();
		for (int i = 0; i < files.size(); i++) {
			assertTrue(visited.add(provider.getCurrentFileName()));
			provider.goForward();
		}
		assertEquals(new HashSet<>(files), visited);
		assertEquals(first, provider.getCurrentFileName());
	}

	@Test
	public void avoidsImmediateRepeatAndReusesHistoryWhenNavigatingBack() {
		List<String> files = List.of("a.jpg", "b.jpg", "c.jpg", "d.jpg");
		CachedRandomFileProvider provider = new CachedRandomFileProvider(
				new FixedFileProvider(files, "a.jpg", "a.jpg", "b.jpg"), null, FlipType.AVOID_REPETITIONS, null);

		assertEquals("a.jpg", provider.getCurrentFileName());
		provider.goForward();
		assertEquals("b.jpg", provider.getCurrentFileName());
		provider.goBackward();
		assertEquals("a.jpg", provider.getCurrentFileName());
		provider.goForward();
		assertEquals("b.jpg", provider.getCurrentFileName());
	}

	@Test
	public void removingLastItemOfCycleSelectsRemainingImage() {
		List<String> files = List.of("a.jpg", "b.jpg");
		CachedRandomFileProvider provider = new CachedRandomFileProvider(
				new FixedFileProvider(files), "b.jpg", FlipType.CYCLICAL_SORTED, null);

		assertEquals("a.jpg", provider.removeCurrentFileName());
		provider.goForward();
		assertEquals("a.jpg", provider.getCurrentFileName());
	}

	@Test
	public void parcelRoundTripKeepsCurrentImageAndBoundsLargeCycle() {
		List<String> files = new ArrayList<>();
		for (int i = 0; i < 250; i++) {
			files.add(String.format(Locale.ROOT, "image-%03d.jpg", i));
		}

		for (String selected : List.of(files.get(0), files.get(125), files.get(249))) {
			CachedRandomFileProvider original = new CachedRandomFileProvider(
					new FixedFileProvider(files), selected, FlipType.CYCLICAL_SORTED, null);
			Parcel parcel = Parcel.obtain();
			try {
				original.writeToParcel(parcel, 0);
				parcel.setDataPosition(0);
				CachedRandomFileProvider restored = CachedRandomFileProvider.CREATOR.createFromParcel(parcel);

				assertEquals(selected, restored.getCurrentFileName());
				Set<String> visited = new HashSet<>();
				for (int i = 0; i < 100; i++) {
					assertTrue(visited.add(restored.getCurrentFileName()));
					restored.goForward();
				}
				assertEquals(selected, restored.getCurrentFileName());
			}
			finally {
				parcel.recycle();
			}
		}
	}

	private static final class FixedFileProvider implements RandomFileProvider {
		private final List<String> files;
		private final Queue<String> draws;

		private FixedFileProvider(final List<String> files, final String... draws) {
			this.files = files;
			this.draws = new ArrayDeque<>(List.of(draws));
		}

		@Override
		public String getRandomFileName() {
			return draws.remove();
		}

		@Override
		public List<String> getAllImageFiles() {
			return files;
		}

		@Override
		public boolean isReady() {
			return true;
		}

		@Override
		public void waitUntilReady() {
			// This fixture always has its files available.
		}

		@Override
		public void executeWhenReady(final Runnable whileLoading, final Runnable afterLoading, final Runnable ifError) {
			afterLoading.run();
		}
	}
}
