package com.sosmesh.app

import com.sosmesh.app.data.DeviceIdRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

// Uses the in-memory FakeDataStore (the real file-based one fails on Windows unit tests).
class DeviceIdRepositoryTest {

    private val store = FakeDataStore()

    @Test fun makesAnIdTheFirstTimeItIsAsked() = runTest {
        val repository = DeviceIdRepository(store, newId = { 4242 })

        assertEquals(4242, repository.getOrCreate())
    }

    @Test fun givesTheSameIdEveryTimeAfterwards() = runTest {
        var made = 0
        val repository = DeviceIdRepository(store, newId = { ++made * 100 }) // 100, then 200 if asked twice

        val first = repository.getOrCreate()
        val second = repository.getOrCreate()

        assertEquals(first, second)
        assertEquals(1, made) // the id was invented only once
    }

    @Test fun survivesRestartingTheApp() = runTest {
        val first = DeviceIdRepository(store, newId = { 4242 }).getOrCreate()

        // A new repository on the same storage is what "closed and reopened the app" looks like.
        val afterRestart = DeviceIdRepository(store, newId = { 9999 }).getOrCreate()

        assertEquals(first, afterRestart) // 4242, NOT the 9999 the new repository would have invented
    }

    @Test fun negativeIdsAreFineBecauseAnyThirtyTwoBitsWillDo() = runTest {
        val repository = DeviceIdRepository(store, newId = { Int.MIN_VALUE })

        assertEquals(Int.MIN_VALUE, repository.getOrCreate())
        assertEquals(Int.MIN_VALUE, repository.getOrCreate())
    }

    @Test fun twoPhonesDoNotShareAnId() = runTest {
        val phoneA = DeviceIdRepository(FakeDataStore(), newId = { 1 })
        val phoneB = DeviceIdRepository(FakeDataStore(), newId = { 2 })

        assertEquals(1, phoneA.getOrCreate())
        assertEquals(2, phoneB.getOrCreate())
    }
}
