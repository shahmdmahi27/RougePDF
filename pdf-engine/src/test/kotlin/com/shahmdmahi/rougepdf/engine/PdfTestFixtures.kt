package com.shahmdmahi.rougepdf.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import java.io.File
import java.io.FileOutputStream

/** Generates deterministic, original PDF and image fixtures for tests (never copyrighted files). */
object PdfTestFixtures {

    fun createTextPdf(file: File, pageCount: Int, title: String = "RougePDF Test"): File {
        PDDocument().use { doc ->
            doc.documentInformation.title = title
            doc.documentInformation.author = "RougePDF Fixture"
            for (i in 1..pageCount) {
                val page = PDPage(PDRectangle.A4)
                doc.addPage(page)
                PDPageContentStream(doc, page).use { stream ->
                    stream.beginText()
                    stream.setFont(PDType1Font.HELVETICA, 14f)
                    stream.newLineAtOffset(72f, 750f)
                    stream.showText("RougePDF fixture page $i of $pageCount")
                    stream.endText()
                }
            }
            doc.save(file)
        }
        return file
    }

    fun createZeroPagePdf(file: File): File {
        PDDocument().use { doc ->
            doc.save(file)
        }
        return file
    }

    fun createCorruptPdf(file: File): File {
        file.writeText("NOT_A_VALID_PDF_HEADER_GARBAGE_BYTES_1234567890")
        return file
    }

    fun createRotatedPdf(file: File): File {
        val rotations = listOf(0, 90, 180, 270)
        PDDocument().use { doc ->
            rotations.forEach { rot ->
                val page = PDPage(PDRectangle.A4)
                page.rotation = rot
                doc.addPage(page)
            }
            doc.save(file)
        }
        return file
    }

    fun createMixedSizesPdf(file: File): File {
        PDDocument().use { doc ->
            doc.addPage(PDPage(PDRectangle.A4))
            doc.addPage(PDPage(PDRectangle.LETTER))
            doc.addPage(PDPage(PDRectangle(PDRectangle.A4.height, PDRectangle.A4.width)))
            doc.save(file)
        }
        return file
    }

    fun createEncryptedPdf(
        file: File,
        userPassword: String,
        ownerPassword: String = "owner-$userPassword",
        keyLength: Int = 256,
        pageCount: Int = 2,
    ): File {
        PDDocument().use { doc ->
            for (i in 1..pageCount) {
                val page = PDPage(PDRectangle.A4)
                doc.addPage(page)
                PDPageContentStream(doc, page).use { stream ->
                    stream.beginText()
                    stream.setFont(PDType1Font.HELVETICA, 12f)
                    stream.newLineAtOffset(60f, 760f)
                    stream.showText("Protected page $i")
                    stream.endText()
                }
            }
            val access = AccessPermission().apply {
                setCanPrint(true)
                setCanExtractContent(false)
            }
            val policy = StandardProtectionPolicy(ownerPassword, userPassword, access).apply {
                encryptionKeyLength = keyLength
                setPermissions(access)
            }
            doc.protect(policy)
            doc.save(file)
        }
        return file
    }

    fun createImageOnlyPdf(file: File, width: Int = 600, height: Int = 800): File {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)
        val paint = android.graphics.Paint().apply { color = Color.rgb(163, 22, 33) }
        for (y in 0 until height step 20) {
            paint.color = Color.rgb((y * 3) % 255, (y * 7) % 255, (y * 11) % 255)
            canvas.drawRect(0f, y.toFloat(), width.toFloat(), (y + 20).toFloat(), paint)
        }
        try {
            PDDocument().use { doc ->
                val page = PDPage(PDRectangle.A4)
                doc.addPage(page)
                val xImg = LosslessFactory.createFromImage(doc, bmp)
                PDPageContentStream(doc, page).use { stream ->
                    stream.drawImage(xImg, 0f, 0f, PDRectangle.A4.width, PDRectangle.A4.height)
                }
                doc.save(file)
            }
        } finally {
            bmp.recycle()
        }
        return file
    }

    fun createPngImage(file: File, width: Int = 300, height: Int = 400, color: Int = Color.rgb(163, 22, 33)): File {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(color)
        try {
            FileOutputStream(file).use { fos ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
        } finally {
            bmp.recycle()
        }
        return file
    }
}
