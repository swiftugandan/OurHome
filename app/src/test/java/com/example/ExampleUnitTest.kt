package com.example

import com.example.data.HouseholdRepository
import com.example.model.BeneficiaryType
import com.example.model.HouseholdCategory
import com.example.model.MemberRole
import com.example.model.ModuleType
import com.example.model.NotificationType
import com.example.model.TaskPriority
import com.example.model.TaskStatus
import com.example.share.IncomingShareParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ExampleUnitTest {

  @Test
  fun computeNextRoutineDueDate_dailyAddsOneDayFromFutureDue() {
    val cal = Calendar.getInstance().apply {
      set(2026, Calendar.MAY, 10, 9, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }
    val base = cal.timeInMillis
    val now = base - 60_000L
    val next = HouseholdRepository.computeNextRoutineDueDate(base, "Daily", now)
    val expected = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }.timeInMillis
    assertEquals(expected, next)
  }

  @Test
  fun computeNextRoutineDueDate_weeklyAndDefaultNullAddSevenDays() {
    val cal = Calendar.getInstance().apply {
      set(2026, Calendar.JUNE, 1, 20, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }
    val base = cal.timeInMillis
    val now = base - 10_000L
    val expected = (cal.clone() as Calendar).apply { add(Calendar.WEEK_OF_YEAR, 1) }.timeInMillis
    assertEquals(expected, HouseholdRepository.computeNextRoutineDueDate(base, "Weekly", now))
    assertEquals(expected, HouseholdRepository.computeNextRoutineDueDate(base, null, now))
    assertEquals(expected, HouseholdRepository.computeNextRoutineDueDate(base, "unknown", now))
  }

  @Test
  fun computeNextRoutineDueDate_monthlyQuarterlyYearly() {
    val cal = Calendar.getInstance().apply {
      set(2026, Calendar.JANUARY, 15, 12, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }
    val base = cal.timeInMillis
    val now = base - 10_000L

    val monthly = (cal.clone() as Calendar).apply { add(Calendar.MONTH, 1) }.timeInMillis
    val quarterly = (cal.clone() as Calendar).apply { add(Calendar.MONTH, 3) }.timeInMillis
    val yearly = (cal.clone() as Calendar).apply { add(Calendar.YEAR, 1) }.timeInMillis

    assertEquals(monthly, HouseholdRepository.computeNextRoutineDueDate(base, "Monthly", now))
    assertEquals(quarterly, HouseholdRepository.computeNextRoutineDueDate(base, "QUARTERLY", now))
    assertEquals(yearly, HouseholdRepository.computeNextRoutineDueDate(base, "yearly", now))
  }

  @Test
  fun computeNextRoutineDueDate_overdueClampsBaseToNow() {
    val oldDue = 1_700_000_000_000L
    val now = 1_780_000_000_000L
    val next = HouseholdRepository.computeNextRoutineDueDate(oldDue, "Daily", now)
    assertTrue(next > now)
    val expectedMin = now + 23 * 3600_000L
    assertTrue(next >= expectedMin)
  }

  @Test
  fun enumSafeValueOf_handlesValidAndUnknownValues() {
    assertEquals(ModuleType.ROUTINE, ModuleType.safeValueOf("ROUTINE"))
    assertEquals(ModuleType.TODO, ModuleType.safeValueOf("UNKNOWN_MODULE"))
    assertEquals(ModuleType.TODO, ModuleType.safeValueOf(null))

    assertEquals(TaskStatus.WAITING_ON_REPLY, TaskStatus.safeValueOf("WAITING_ON_REPLY"))
    assertEquals(TaskStatus.NOT_STARTED, TaskStatus.safeValueOf("BAD"))

    assertEquals(TaskPriority.URGENT, TaskPriority.safeValueOf("URGENT"))
    assertEquals(TaskPriority.MEDIUM, TaskPriority.safeValueOf(null))

    assertEquals(HouseholdCategory.FINANCE_LEGAL, HouseholdCategory.safeValueOf("FINANCE_LEGAL"))
    assertEquals(HouseholdCategory.GENERAL, HouseholdCategory.safeValueOf("OTHER"))

    assertEquals(MemberRole.READ_ONLY, MemberRole.safeValueOf("READ_ONLY"))
    assertEquals(MemberRole.MEMBER, MemberRole.safeValueOf("OWNER"))

    assertEquals(BeneficiaryType.PROPERTY, BeneficiaryType.safeValueOf("PROPERTY"))
    assertEquals(BeneficiaryType.FAMILY, BeneficiaryType.safeValueOf(null))

    assertEquals(NotificationType.INACTIVITY, NotificationType.safeValueOf("INACTIVITY"))
    assertEquals(NotificationType.AI_SUGGESTION, NotificationType.safeValueOf("BOGUS"))
  }

  @Test
  fun stripHtmlBasic_extractsReadableLinesAndDecodesEntities() {
    val html = "<div><p>Swim&amp;Fun booking<br/>Deadline: Sunday 8:00 PM</p><li>Bring goggles</li></div>"
    val stripped = IncomingShareParser.stripHtmlBasic(html)
    assertEquals("Swim&Fun booking\nDeadline: Sunday 8:00 PM\n- Bring goggles", stripped)
  }

  @Test
  fun parseRfc822EmailText_extractsHeadersAndMultipartPlainBody() {
    val rawEml = """
      From: Coach Sarah <sarah@music.co.uk>
      Reply-To: office@music.co.uk
      Subject: Cello Recital & Practice
       Schedule
      Content-Type: multipart/alternative; boundary="b123"

      --b123
      Content-Type: text/plain; charset="UTF-8"

      Please confirm Daniel's Tuesday 4 PM slot before Friday.
      --b123
      Content-Type: text/html; charset="UTF-8"

      <p>HTML fallback</p>
      --b123--
    """.trimIndent()

    val parsed = IncomingShareParser.parseRfc822EmailText(rawEml)
    assertEquals("Cello Recital & Practice Schedule", parsed.subject)
    assertEquals(listOf("sarah@music.co.uk", "office@music.co.uk"), parsed.emailAddresses)
    assertEquals("Please confirm Daniel's Tuesday 4 PM slot before Friday.", parsed.body)
  }

  @Test
  fun parseRfc822EmailText_fallsBackToHtmlWhenNoPlainPart() {
    val rawEml = """
      From: School Office <admin@school.org>
      Subject: Lunch Order Cutoff
      Content-Type: text/html

      <p>Submit meal choices by Sunday 8 PM.</p>
    """.trimIndent()

    val parsed = IncomingShareParser.parseRfc822EmailText(rawEml)
    assertEquals("Lunch Order Cutoff", parsed.subject)
    assertEquals(listOf("admin@school.org"), parsed.emailAddresses)
    assertEquals("Submit meal choices by Sunday 8 PM.", parsed.body)
  }

  @Test
  fun buildShareSummaryText_formatsNonBlankFields() {
    val summary = IncomingShareParser.buildShareSummaryText(
      subject = "Swim Gala Permission",
      body = "Sign form online by Thursday.",
      emailHints = listOf("coach@swim.org"),
      attachmentName = "gala_info.pdf"
    )
    assertTrue(summary.contains("Subject: Swim Gala Permission"))
    assertTrue(summary.contains("Contacts: coach@swim.org"))
    assertTrue(summary.contains("Attachment: gala_info.pdf"))
    assertTrue(summary.contains("Sign form online by Thursday."))
    assertEquals("", IncomingShareParser.buildShareSummaryText(null, null, emptyList(), null))
  }
}
