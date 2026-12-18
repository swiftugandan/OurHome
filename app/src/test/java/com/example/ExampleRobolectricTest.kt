package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.data.AiCoPilotRepository
import com.example.model.HouseholdCategory
import com.example.model.ModuleType
import com.example.model.TaskPriority
import com.example.share.InviteQrCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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

  @Test
  fun `invite QR code encodes and decodes round-trip cleanly`() {
    val code = "H7K9M2"
    val matrix = InviteQrCodec.encodeMatrix(code)
    assertNotNull("Expected valid QR BitMatrix", matrix)
    val qr = matrix!!

    val quiet = 4
    val scale = 8
    val totalPx = (qr.width + quiet * 2) * scale
    val pixels = IntArray(totalPx * totalPx) { Color.WHITE }
    val dark = Color.rgb(0x16, 0x3D, 0x3B)

    for (y in 0 until qr.height) {
      for (x in 0 until qr.width) {
        if (qr.get(x, y)) {
          val startX = (x + quiet) * scale
          val startY = (y + quiet) * scale
          for (dy in 0 until scale) {
            val rowOffset = (startY + dy) * totalPx
            for (dx in 0 until scale) {
              pixels[rowOffset + startX + dx] = dark
            }
          }
        }
      }
    }

    val bitmap = Bitmap.createBitmap(totalPx, totalPx, Bitmap.Config.ARGB_8888)
    bitmap.setPixels(pixels, 0, totalPx, 0, 0, totalPx, totalPx)

    val decoded = InviteQrCodec.decodeWithZxing(bitmap)
    assertEquals(code, decoded)
  }

  @Test
  fun `extractInviteCodeFromRawPayload handles plain codes and deep links`() {
    assertEquals("ABC123", InviteQrCodec.extractInviteCodeFromRawPayload("abc123"))
    assertEquals("XY9Z42", InviteQrCodec.extractInviteCodeFromRawPayload("ourhome://join?code=xy9z42"))
    assertEquals("QW78RT", InviteQrCodec.extractInviteCodeFromRawPayload("https://ourhome.app/join/qw78rt"))
    assertNull(InviteQrCodec.extractInviteCodeFromRawPayload("NONE"))
    assertNull(InviteQrCodec.extractInviteCodeFromRawPayload(""))
  }
}
