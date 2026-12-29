package com.daymark.reminder

import com.daymark.reminder.domain.ReminderDomainSelfTest
import org.junit.Test

class ReminderDomainRegressionTest {
    @Test
    fun existingDomainAndYesterdayCopyCasesPass() {
        ReminderDomainSelfTest.main(emptyArray())
    }
}
