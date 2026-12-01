package com.vgleadsheets.fixture.startup

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Test

class OnceReporterTest {
    @Test
    fun `reports nothing until the first content composes`() {
        val reports = AtomicInteger()
        OnceReporter { reports.incrementAndGet() }

        assertEquals(0, reports.get())
    }

    @Test
    fun `reports the first content once however often content composes`() {
        val reports = AtomicInteger()
        val reporter = OnceReporter { reports.incrementAndGet() }

        repeat(50) { reporter() }

        assertEquals(1, reports.get())
    }

    @Test
    fun `a new reporter for a recreated Activity reports again`() {
        val reports = AtomicInteger()

        repeat(3) {
            val reporter = OnceReporter { reports.incrementAndGet() }
            reporter()
            reporter()
        }

        assertEquals(3, reports.get())
    }

    @Test
    fun `reports once when rows compose from several threads at the same time`() {
        val reports = AtomicInteger()
        val reporter = OnceReporter { reports.incrementAndGet() }
        val threads = 8
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(threads)

        val done = (1..threads).map {
            pool.submit {
                start.await()
                repeat(100) { reporter() }
            }
        }
        start.countDown()
        done.forEach { it.get() }
        pool.shutdown()

        assertEquals(1, reports.get())
    }
}
