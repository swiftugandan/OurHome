package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AiCoPilotRepository
import com.example.model.HouseholdCategory
import com.example.model.ModuleType
import com.example.model.TaskPriority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `parseTaskListJson extracts multiple tasks across modules`() {
    val raw = """
      {
        "tasks": [
          {
            "title": "Book Daniel's cello lesson",
            "moduleType": "TODO",
            "priority": "HIGH",
            "category": "MUSIC_CREATIVE",
            "assigneeName": "Sarah",
            "beneficiaryName": "Daniel",
            "portalUrl": "https://music.example.org",
            "referenceCode": "MT-4827",
            "reminderLeadHours": 4
          },
          {
            "title": "Order school lunches",
            "moduleType": "ROUTINE",
            "priority": "MEDIUM",
            "category": "SCHOOL_CLUBS",
            "beneficiaryName": "Leo",
            "cutoffRule": "Every Sunday 8:00 PM",
            "recurrenceCadence": "WEEKLY"
          },
          {
            "title": "Encourage daily reading",
            "moduleType": "VALUE",
            "priority": "LOW",
            "category": "CHILD_DEVELOPMENT",
            "beneficiaryName": "Whole Family"
          },
          {
            "title": "   "
          }
        ]
      }
    """.trimIndent()

    val drafts = AiCoPilotRepository.parseTaskListJson(raw)
    assertEquals(3, drafts.size)

    assertEquals("Book Daniel's cello lesson", drafts[0].title)
    assertEquals(ModuleType.TODO, drafts[0].moduleType)
    assertEquals(TaskPriority.HIGH, drafts[0].priority)
    assertEquals(HouseholdCategory.MUSIC_CREATIVE, drafts[0].category)
    assertEquals("Sarah", drafts[0].assigneeName)
    assertEquals("https://music.example.org", drafts[0].portalUrl)
    assertEquals("MT-4827", drafts[0].referenceCode)
    assertEquals(4L, drafts[0].reminderLeadHours)

    assertEquals("Order school lunches", drafts[1].title)
    assertEquals(ModuleType.ROUTINE, drafts[1].moduleType)
    assertEquals("Every Sunday 8:00 PM", drafts[1].cutoffRule)
    assertEquals("WEEKLY", drafts[1].recurrenceCadence)

    assertEquals("Encourage daily reading", drafts[2].title)
    assertEquals(ModuleType.VALUE, drafts[2].moduleType)
    assertTrue(drafts[0].id != drafts[1].id)
  }

  @Test
  fun `parseTaskListJson handles empty and single-object fallback`() {
    assertTrue(AiCoPilotRepository.parseTaskListJson("").isEmpty())
    assertTrue(AiCoPilotRepository.parseTaskListJson("""{"tasks": []}""").isEmpty())

    val singleFallback = AiCoPilotRepository.parseTaskListJson(
      """{"title": "Pay swim club fee", "moduleType": "TODO", "priority": "URGENT", "beneficiaryName": "Maya"}"""
    )
    assertEquals(1, singleFallback.size)
    assertEquals("Pay swim club fee", singleFallback[0].title)
    assertEquals(TaskPriority.URGENT, singleFallback[0].priority)
    assertEquals("Maya", singleFallback[0].beneficiaryName)
  }
}
