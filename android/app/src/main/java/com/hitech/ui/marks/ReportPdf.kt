package com.hitech.ui.marks

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.hitech.data.remote.ReportCardsDto
import com.hitech.utils.Dates
import com.hitech.utils.clean
import java.io.File

/** Draws the report card with the platform PdfDocument (no extra libraries) and opens it. */
object ReportPdf {
    private const val W = 595
    private const val H = 842
    private const val M = 40f

    fun create(context: Context, card: ReportCardsDto): File {
        val doc = PdfDocument()
        val ink = Paint().apply { color = Color.BLACK; textSize = 11f; isAntiAlias = true }
        val bold = Paint(ink).apply { typeface = Typeface.DEFAULT_BOLD }
        val title = Paint(bold).apply { textSize = 22f }
        val line = Paint().apply { color = Color.BLACK; strokeWidth = 1.5f }
        val fillY = Paint().apply { color = Color.parseColor("#FFD93D"); style = Paint.Style.FILL }

        var pageNo = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo).create())
        var c = page.canvas
        var y = 0f

        fun header() {
            c.drawRect(0f, 0f, W.toFloat(), 70f, fillY)
            c.drawRect(0f, 68f, W.toFloat(), 71f, line)
            c.drawText("HITECH SCHOOL", M, 34f, title)
            c.drawText("Report Card", M, 56f, bold)
            y = 100f
        }
        fun newPage() {
            doc.finishPage(page)
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo).create())
            c = page.canvas
            header()
        }
        header()

        val s = card.student
        c.drawText("Name: ${s.fullName}", M, y, bold); y += 16f
        c.drawText("Class: ${s.className.orEmpty()}-${s.section.orEmpty()}    Roll no: ${s.rollNo.orEmpty()}", M, y, ink); y += 16f
        c.drawText("Generated: ${Dates.pretty(Dates.today())}", M, y, ink); y += 24f

        if (card.exams.isEmpty()) c.drawText("No marks recorded yet.", M, y, ink)

        for (e in card.exams) {
            val needed = 40f + (e.subjects.size + 2) * 20f
            if (y + needed > H - 50) newPage()
            c.drawText(e.exam.uppercase(), M, y, bold.apply { textSize = 13f }); bold.textSize = 11f
            y += 8f
            c.drawLine(M, y, W - M, y, line); y += 16f
            c.drawText("Subject", M, y, bold)
            c.drawText("Marks", 300f, y, bold)
            c.drawText("Out of", 370f, y, bold)
            c.drawText("%", 440f, y, bold)
            c.drawText("Grade", 490f, y, bold)
            y += 6f
            c.drawLine(M, y, W - M, y, line); y += 14f
            for (sub in e.subjects) {
                c.drawText(sub.subject, M, y, ink)
                c.drawText(sub.marks.clean(), 300f, y, ink)
                c.drawText(sub.maxMarks.clean(), 370f, y, ink)
                c.drawText(sub.percent.clean(), 440f, y, ink)
                c.drawText(sub.grade, 490f, y, ink)
                y += 18f
            }
            c.drawLine(M, y - 8f, W - M, y - 8f, line)
            c.drawText("TOTAL", M, y + 6f, bold)
            c.drawText(e.total.clean(), 300f, y + 6f, bold)
            c.drawText(e.maxTotal.clean(), 370f, y + 6f, bold)
            c.drawText(e.percent.clean(), 440f, y + 6f, bold)
            c.drawText(e.grade, 490f, y + 6f, bold)
            y += 40f
        }
        c.drawText("Grading: A1 91+, A2 81+, B1 71+, B2 61+, C1 51+, C2 41+, D 33+, E below 33", M, (H - 30).toFloat(), ink)
        doc.finishPage(page)

        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val safe = s.fullName.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').ifEmpty { "student" }
        val file = File(dir, "ReportCard_$safe.pdf")
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun open(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val view = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(view, "Open report card").apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        context.startActivity(chooser)
    }
}
