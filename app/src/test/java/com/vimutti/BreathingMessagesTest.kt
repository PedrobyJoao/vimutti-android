package com.vimutti

import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class BreathingMessagesTest {
    @Test fun `breathing messages contains at least one message`() {
        assertTrue(
            RuntimeEnvironment.getApplication().resources
                .getStringArray(R.array.breathing_messages).isNotEmpty(),
        )
    }
}
