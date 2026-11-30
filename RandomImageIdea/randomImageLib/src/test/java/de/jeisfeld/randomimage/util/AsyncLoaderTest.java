package de.jeisfeld.randomimage.util;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class AsyncLoaderTest {
	@Test(timeout = 10000)
	public void coalescesRequestsDuringLoadAndSignalsReadinessAfterReload() throws InterruptedException {
		CountDownLatch firstPassStarted = new CountDownLatch(1);
		CountDownLatch releaseFirstPass = new CountDownLatch(1);
		CountDownLatch secondPassStarted = new CountDownLatch(1);
		CountDownLatch releaseSecondPass = new CountDownLatch(1);
		AtomicInteger passes = new AtomicInteger();

		AsyncLoader loader = new AsyncLoader(() -> {
			int pass = passes.incrementAndGet();
			if (pass == 1) {
				firstPassStarted.countDown();
				waitForRelease(releaseFirstPass);
			}
			else if (pass == 2) {
				secondPassStarted.countDown();
				waitForRelease(releaseSecondPass);
			}
		});

		try {
			loader.load();
			assertTrue(firstPassStarted.await(5, TimeUnit.SECONDS));
			assertFalse(loader.isReady());
			loader.load();
			loader.load();
			loader.load();

			releaseFirstPass.countDown();
			assertTrue(secondPassStarted.await(5, TimeUnit.SECONDS));
			assertFalse(loader.isReady());
			releaseSecondPass.countDown();

			loader.waitUntilReady();
			assertTrue(loader.isReady());
			assertEquals(2, passes.get());
		}
		finally {
			releaseFirstPass.countDown();
			releaseSecondPass.countDown();
		}
	}

	private static void waitForRelease(final CountDownLatch latch) {
		try {
			latch.await();
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}
}
