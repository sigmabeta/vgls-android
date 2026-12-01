package com.vgleadsheets.fixture

import kotlin.random.Random

/**
 * A small PDF 1.4 writer that draws something shaped like a lead sheet: a title, then systems of five
 * staff lines with barlines, chord symbols, and stemmed noteheads. Everything is a vector path (the
 * text is a dot-matrix font made of rectangles), so no fonts are embedded or looked up, and the
 * renderer has real path work to do on every page. Streams are uncompressed, so the bytes depend only
 * on this code and the arguments, never on a zlib version.
 *
 * Coordinates are kept in tenths of a point and formatted by hand, so nothing here depends on a locale.
 */
@Suppress("MagicNumber")
object FixturePdf {
    const val PAGE_WIDTH = 612
    const val PAGE_HEIGHT = 792

    private const val SYSTEMS_PER_PAGE = 9
    private const val SYSTEM_PITCH = 700
    private const val FIRST_STAFF_TOP = 6_500
    private const val STAFF_LEFT = 400
    private const val STAFF_RIGHT = 5_720
    private const val STAFF_SPACING = 80
    private const val BARS_PER_SYSTEM = 4
    private const val ELLIPSE_KAPPA_PERMILLE = 552

    fun build(pageCount: Int, seed: Long): ByteArray {
        require(pageCount >= 1) { "A PDF needs at least one page" }
        val random = Random(seed)
        val body = PdfBody()
        // Object numbers: 1 catalog, 2 page tree, then a page object and a content stream per page.
        body.add(1, "<< /Type /Catalog /Pages 2 0 R >>")
        val kids = (0 until pageCount).joinToString(" ") { "${3 + it * 2} 0 R" }
        body.add(2, "<< /Type /Pages /Kids [$kids] /Count $pageCount >>")
        for (page in 0 until pageCount) {
            val pageObject = 3 + page * 2
            val content = pageContent(page + 1, pageCount, seed, random)
            body.add(
                pageObject,
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $PAGE_WIDTH $PAGE_HEIGHT] " +
                    "/Resources << >> /Contents ${pageObject + 1} 0 R >>",
            )
            body.add(pageObject + 1, "<< /Length ${content.length} >>\nstream\n$content\nendstream")
        }
        return body.finish(rootObject = 1)
    }

    private fun pageContent(page: Int, pages: Int, seed: Long, random: Random): String = buildString {
        append("0 g\n0.6 w\n")
        text("FIXTURE SHEET", 400, 7_450, 40)
        text("PAGE $page OF $pages  $seed", 400, 7_150, 18)
        for (system in 0 until SYSTEMS_PER_PAGE) {
            val top = FIRST_STAFF_TOP - system * SYSTEM_PITCH
            staff(top, random)
        }
    }

    private fun StringBuilder.staff(top: Int, random: Random) {
        for (line in 0 until 5) {
            val y = top - line * STAFF_SPACING
            append("${f(STAFF_LEFT)} ${f(y)} m ${f(STAFF_RIGHT)} ${f(y)} l S\n")
        }
        val bottom = top - 4 * STAFF_SPACING
        val barWidth = (STAFF_RIGHT - STAFF_LEFT) / BARS_PER_SYSTEM
        for (bar in 0..BARS_PER_SYSTEM) {
            val x = STAFF_LEFT + bar * barWidth
            append("${f(x)} ${f(bottom)} m ${f(x)} ${f(top)} l S\n")
        }
        for (bar in 0 until BARS_PER_SYSTEM) {
            val barLeft = STAFF_LEFT + bar * barWidth
            text(chordSymbol(random), barLeft + 60, top + 260, 14)
            val notes = 4 + random.nextInt(3)
            for (note in 0 until notes) {
                val x = barLeft + 120 + note * ((barWidth - 200) / notes)
                // Half-steps above the bottom line: from below the staff to above it.
                val y = bottom + random.nextInt(-3, 12) * STAFF_SPACING / 2
                notehead(x, y, stemUp = y < top - 2 * STAFF_SPACING)
            }
        }
    }

    private fun chordSymbol(random: Random): String {
        val root = ROOTS[random.nextInt(ROOTS.length)]
        val quality = QUALITIES[random.nextInt(QUALITIES.size)]
        return "$root$quality"
    }

    private fun StringBuilder.notehead(x: Int, y: Int, stemUp: Boolean) {
        val rx = 45
        val ry = 32
        val kx = rx * ELLIPSE_KAPPA_PERMILLE / 1_000
        val ky = ry * ELLIPSE_KAPPA_PERMILLE / 1_000
        append("${f(x + rx)} ${f(y)} m\n")
        append("${f(x + rx)} ${f(y + ky)} ${f(x + kx)} ${f(y + ry)} ${f(x)} ${f(y + ry)} c\n")
        append("${f(x - kx)} ${f(y + ry)} ${f(x - rx)} ${f(y + ky)} ${f(x - rx)} ${f(y)} c\n")
        append("${f(x - rx)} ${f(y - ky)} ${f(x - kx)} ${f(y - ry)} ${f(x)} ${f(y - ry)} c\n")
        append("${f(x + kx)} ${f(y - ry)} ${f(x + rx)} ${f(y - ky)} ${f(x + rx)} ${f(y)} c f\n")
        val stemX = if (stemUp) x + rx else x - rx
        val stemEnd = if (stemUp) y + 280 else y - 280
        append("${f(stemX)} ${f(y)} m ${f(stemX)} ${f(stemEnd)} l S\n")
    }

    /** Draws [text] in the dot-matrix font; [dot] is the size of one font pixel in tenths of a point. */
    private fun StringBuilder.text(text: String, x: Int, y: Int, dot: Int) {
        var cursor = x
        for (char in text) {
            FixtureGlyphs.rows(char)?.forEachIndexed { row, pattern -> glyphRow(pattern, cursor, y - row * dot, dot) }
            cursor += (FixtureGlyphs.WIDTH + 1) * dot
        }
    }

    /** One rectangle per run of ink in a glyph row, so a letter costs a few operators, not one per dot. */
    private fun StringBuilder.glyphRow(pattern: String, left: Int, top: Int, dot: Int) {
        var column = 0
        while (column < pattern.length) {
            if (pattern[column] != '#') {
                column++
                continue
            }
            val start = column
            while (column < pattern.length && pattern[column] == '#') column++
            append("${f(left + start * dot)} ${f(top - dot)} ${f((column - start) * dot)} ${f(dot)} re f\n")
        }
    }

    private fun f(tenths: Int): String {
        val sign = if (tenths < 0) "-" else ""
        val absolute = if (tenths < 0) -tenths else tenths
        return "$sign${absolute / 10}.${absolute % 10}"
    }

    private const val ROOTS = "ABCDEFG"
    private val QUALITIES = listOf("", "-7", "7", "-", "9", "6")

    /** Accumulates numbered objects and emits the file with a correct cross-reference table. */
    private class PdfBody {
        private val objects = sortedMapOf<Int, String>()

        fun add(number: Int, content: String) {
            objects[number] = content
        }

        fun finish(rootObject: Int): ByteArray {
            val out = StringBuilder("%PDF-1.4\n")
            // A comment of high-bit bytes tells transfer tools the file is binary.
            out.append("%âãÏÓ\n")
            val offsets = IntArray(objects.size + 1)
            for ((number, content) in objects) {
                offsets[number] = out.length
                out.append("$number 0 obj\n$content\nendobj\n")
            }
            val xref = out.length
            out.append("xref\n0 ${objects.size + 1}\n")
            out.append("0000000000 65535 f \n")
            for (number in 1..objects.size) {
                out.append(offsets[number].toString().padStart(XREF_DIGITS, '0')).append(" 00000 n \n")
            }
            out.append("trailer\n<< /Size ${objects.size + 1} /Root $rootObject 0 R >>\n")
            out.append("startxref\n$xref\n%%EOF\n")
            // Every character is ASCII or Latin-1, so one char is one byte and the offsets above hold.
            return out.toString().toByteArray(Charsets.ISO_8859_1)
        }
    }

    private const val XREF_DIGITS = 10
}
