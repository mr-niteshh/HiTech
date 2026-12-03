package com.hitech.utils

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.hitech.data.remote.AttendanceReportRowDto
import com.hitech.data.remote.FeeStatusDto
import com.hitech.data.remote.PaymentDto
import java.io.File

/** On-device PDF / CSV generation (platform PdfDocument, no extra libraries) plus open/share helpers. */
object Exports {
    private const val W = 595
    private const val H = 842
    private const val M = 40f

    private fun dir(context: Context) = File(context.cacheDir, "reports").apply { mkdirs() }
    private fun safe(s: String) = s.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').ifEmpty { "file" }
    private fun money(v: Double) = "Rs. " + String.format(java.util.Locale.US, "%,.0f", v)

    private class Pens {
        val ink = Paint().apply { color = Color.BLACK; textSize = 11f; isAntiAlias = true }
        val bold = Paint(ink).apply { typeface = Typeface.DEFAULT_BOLD }
        val title = Paint(bold).apply { textSize = 22f }
        val big = Paint(bold).apply { textSize = 18f }
        val line = Paint().apply { color = Color.BLACK; strokeWidth = 1.5f }
        val yellow = Paint().apply { color = Color.parseColor("#FFD93D"); style = Paint.Style.FILL }
        val red = Paint(bold).apply { color = Color.parseColor("#C0392B") }
        val green = Paint(bold).apply { color = Color.parseColor("#1E8E5A") }
    }

    private fun banner(c: android.graphics.Canvas, p: Pens, subtitle: String) {
        c.drawRect(0f, 0f, W.toFloat(), 70f, p.yellow)
        c.drawRect(0f, 68f, W.toFloat(), 71f, p.line)
        c.drawText("HITECH SCHOOL", M, 34f, p.title)
        c.drawText(subtitle, M, 56f, p.bold)
    }

    // ------------------------------------------------------------ fee receipt

    fun receiptPdf(context: Context, fee: FeeStatusDto, payment: PaymentDto): File {
        val p = Pens()
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, 1).create())
        val c = page.canvas
        banner(c, p, "Fee Receipt")

        val no = "R-" + payment.id.takeLast(6).uppercase()
        // payments up to and including this one, oldest first
        val ordered = fee.payments.sortedWith(compareBy({ it.date }, { it.id }))
        val upto = ordered.takeWhile { it.id != payment.id }.sumOf { it.amount } + payment.amount
        val balance = (fee.total - upto).coerceAtLeast(0.0)

        var y = 110f
        c.drawText("Receipt no: $no", M, y, p.bold)
        c.drawText("Date: ${Dates.pretty(payment.date)}", W - M - 190f, y, p.ink)
        y += 12f
        c.drawLine(M, y, W - M, y, p.line); y += 24f

        fun row(label: String, value: String, valuePaint: Paint = p.ink) {
            c.drawText(label, M, y, p.ink)
            c.drawText(value, 220f, y, valuePaint)
            y += 24f
        }
        val s = fee.student
        row("Student", s.fullName, p.bold)
        row("Class", "${s.className.orEmpty()}-${s.section.orEmpty()}   Roll no: ${s.rollNo.orEmpty()}")
        row("Total fee", money(fee.total))
        row("Paid in earlier payments", money(upto - payment.amount))
        payment.note?.takeIf { it.isNotBlank() }?.let { row("Note", it) }
        y += 4f
        c.drawLine(M, y, W - M, y, p.line); y += 30f
        c.drawText("AMOUNT PAID", M, y, p.bold)
        c.drawText(money(payment.amount), 220f, y, p.big)
        y += 34f
        c.drawText("Balance due", M, y, p.bold)
        c.drawText(money(balance), 220f, y, if (balance > 0) p.red else p.green)
        y += 12f
        c.drawLine(M, y, W - M, y, p.line); y += 60f
        c.drawText("This is a computer generated receipt.", M, y, p.ink)
        c.drawText("Authorised signature", W - M - 130f, y + 40f, p.ink)
        c.drawLine(W - M - 150f, y + 28f, W - M, y + 28f, p.line)

        doc.finishPage(page)
        val file = File(dir(context), "Receipt_${safe(s.fullName)}_$no.pdf")
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        return file
    }

    // ------------------------------------------------------------ attendance report

    fun attendancePdf(context: Context, cls: String, sec: String, month: String, rows: List<AttendanceReportRowDto>): File {
        val p = Pens()
        val doc = PdfDocument()
        var pageNo = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo).create())
        var c = page.canvas
        var y = 0f
        val sub = "Attendance Report · Class $cls-$sec · ${Dates.monthTitle(month)}"

        fun tableHead() {
            c.drawText("Roll", M, y, p.bold); c.drawText("Name", M + 45f, y, p.bold)
            c.drawText("P", 340f, y, p.bold); c.drawText("A", 380f, y, p.bold)
            c.drawText("L", 420f, y, p.bold); c.drawText("%", 470f, y, p.bold)
            y += 6f; c.drawLine(M, y, W - M, y, p.line); y += 16f
        }
        fun newPage() {
            doc.finishPage(page)
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo).create())
            c = page.canvas
            banner(c, p, sub)
            y = 100f
            tableHead()
        }
        banner(c, p, sub)
        y = 100f

        val counted = rows.filter { it.total > 0 }
        val avg = if (counted.isEmpty()) 0.0 else counted.sumOf { it.percent } / counted.size
        val below = counted.count { it.percent < 75 }
        c.drawText("Students: ${rows.size}    Class average: ${avg.clean()}%    Below 75%: $below", M, y, p.bold)
        y += 12f; c.drawLine(M, y, W - M, y, p.line); y += 20f
        tableHead()
        for (r in rows) {
            if (y > H - 60) newPage()
            val low = r.total > 0 && r.percent < 75
            c.drawText(r.rollNo, M, y, p.ink)
            c.drawText(r.fullName.take(34), M + 45f, y, p.ink)
            c.drawText(r.present.toString(), 340f, y, p.ink)
            c.drawText(r.absent.toString(), 380f, y, p.ink)
            c.drawText(r.late.toString(), 420f, y, p.ink)
            c.drawText(if (r.total == 0) "-" else r.percent.clean() + "%", 470f, y, if (low) p.red else p.ink)
            y += 18f
        }
        c.drawText("P = present, A = absent, L = late (late counts as attended). Red = below 75%.", M, (H - 30).toFloat(), p.ink)
        doc.finishPage(page)
        val file = File(dir(context), "Attendance_${cls}${sec}_$month.pdf")
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun attendanceCsv(context: Context, cls: String, sec: String, month: String, rows: List<AttendanceReportRowDto>): File {
        fun q(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
        val sb = StringBuilder("﻿Roll,Name,Present,Absent,Late,Total days,Percent\n")
        for (r in rows) {
            sb.append(q(r.rollNo)).append(',').append(q(r.fullName)).append(',')
                .append(r.present).append(',').append(r.absent).append(',').append(r.late).append(',')
                .append(r.total).append(',').append(if (r.total == 0) "" else r.percent.clean()).append('\n')
        }
        val file = File(dir(context), "Attendance_${cls}${sec}_$month.csv")
        file.writeText(sb.toString())
        return file
    }

    // ------------------------------------------------------------ open / share

    private fun uri(context: Context, file: File) =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun view(context: Context, file: File, mime: String) {
        val i = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri(context, file), mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(i, "Open").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun share(context: Context, file: File, mime: String) {
        val i = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri(context, file))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(i, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
