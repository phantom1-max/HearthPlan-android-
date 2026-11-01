package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.model.*
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

object PdfExporter {

    private const val PAGE_WIDTH = 842 // A4 Landscape points (approx 11.69 inches @ 72 dpi)
    private const val PAGE_HEIGHT = 595 // A4 Landscape height (approx 8.27 inches)
    private const val PAGE_WIDTH_HIRES = 2384 // 300 DPI high-definition width
    private const val PAGE_HEIGHT_HIRES = 1684 // 300 DPI high-definition height

    fun exportProjectToPdf(context: Context, project: Project): File {
        val pdfDocument = PdfDocument()

        val bgPaint = Paint().apply { color = Color.WHITE; style = Paint.Style.FILL }
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subheaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 12f
        }
        val disclaimerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(148, 163, 184)
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
        }

        val wallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val wallFillPaint = Paint().apply {
            color = Color.rgb(248, 250, 252)
            style = Paint.Style.FILL
        }
        val plotBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            pathEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f)
        }
        val furniturePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85)
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }
        val furnitureFillPaint = Paint().apply {
            color = Color.rgb(241, 245, 249)
            style = Paint.Style.FILL
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val dimTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 9.5f
            textAlign = Paint.Align.CENTER
        }

        val dateStr = SimpleDateFormat("MMM dd, yyyy", Locale.US).format(Date())

        for ((index, floor) in project.floors.withIndex()) {
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, index + 1).create()
            val page = pdfDocument.startPage(pageInfo)
            val canvas = page.canvas

            // Background
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), bgPaint)

            // Header Banner
            canvas.drawText("HEARTHPLAN — ${project.name.uppercase()}", 40f, 45f, headerPaint)
            val plotDimStr = if (project.isIrregularPlot) {
                "Plot: Front ${project.unit.format(project.plotWidth1)}, Rear ${project.unit.format(project.plotWidth2)}, Left ${project.unit.format(project.plotLength1)}, Right ${project.unit.format(project.plotLength2)}"
            } else {
                "Plot: ${project.unit.format(project.plotLength)} × ${project.unit.format(project.plotBreadth)}"
            }
            canvas.drawText(
                "${floor.name} (Level ${floor.level + 1}) | $plotDimStr | Date: $dateStr",
                40f,
                65f,
                subheaderPaint
            )

            // Divider line
            canvas.drawLine(40f, 75f, (PAGE_WIDTH - 40).toFloat(), 75f, Paint().apply {
                color = Color.rgb(226, 232, 240)
                strokeWidth = 1f
            })

            // Calculate drawing area and scale factor
            val drawingLeft = 40f
            val drawingTop = 90f
            val drawingWidth = (PAGE_WIDTH - 80).toFloat()
            val drawingHeight = (PAGE_HEIGHT - 160).toFloat()

            val maxDimensionX = maxOf(project.plotLength, floor.length, 1f)
            val maxDimensionY = maxOf(project.plotBreadth, floor.breadth, 1f)
            val scale = minOf(drawingWidth / maxDimensionX, drawingHeight / maxDimensionY) * 0.9f

            val originX = drawingLeft + (drawingWidth - maxDimensionX * scale) / 2f
            val originY = drawingTop + (drawingHeight - maxDimensionY * scale) / 2f

            // Draw Plot Boundary
            if (project.isIrregularPlot) {
                val poly = android.graphics.Path().apply {
                    val pTopLeft = Pair(originX, originY)
                    val pTopRight = Pair(originX + project.plotWidth2 * scale, originY)
                    val pBottomRight = Pair(originX + project.plotWidth1 * scale, originY + project.plotLength2 * scale)
                    val pBottomLeft = Pair(originX, originY + project.plotLength1 * scale)
                    moveTo(pTopLeft.first, pTopLeft.second)
                    lineTo(pTopRight.first, pTopRight.second)
                    lineTo(pBottomRight.first, pBottomRight.second)
                    lineTo(pBottomLeft.first, pBottomLeft.second)
                    close()
                }
                canvas.drawPath(poly, plotBorderPaint)
            } else {
                val plotRight = originX + project.plotLength * scale
                val plotBottom = originY + project.plotBreadth * scale
                canvas.drawRect(originX, originY, plotRight, plotBottom, plotBorderPaint)
            }

            // Draw Rooms
            for (room in floor.rooms) {
                val rx = originX + room.x * scale
                val ry = originY + room.y * scale
                val rw = room.length * scale
                val rh = room.breadth * scale

                // Room Fill & Outline
                canvas.drawRect(rx, ry, rx + rw, ry + rh, wallFillPaint)
                canvas.drawRect(rx, ry, rx + rw, ry + rh, wallPaint)

                // Room Labels
                if (rw > 50f && rh > 35f) {
                    val cx = rx + rw / 2f
                    val cy = ry + rh / 2f
                    canvas.drawText(room.name, cx, cy - 4f, textPaint)
                    val dimStr = "${project.unit.format(room.length)} × ${project.unit.format(room.breadth)} (${project.unit.formatArea(room.areaSqMeters)})"
                    canvas.drawText(dimStr, cx, cy + 12f, dimTextPaint)
                }

                // Draw Doors
                for (door in room.doors) {
                    val dw = door.widthMeters * scale
                    val doff = door.offsetMeters * scale
                    val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(37, 99, 235)
                        style = Paint.Style.STROKE
                        strokeWidth = 1.2f
                    }
                    when (door.wall) {
                        WallEdge.BOTTOM -> {
                            val dx = rx + doff
                            val dy = ry + rh
                            canvas.drawArc(dx, dy - dw, dx + dw * 2f, dy + dw, 180f, 90f, true, arcPaint)
                        }
                        WallEdge.TOP -> {
                            val dx = rx + doff
                            val dy = ry
                            canvas.drawArc(dx, dy - dw, dx + dw * 2f, dy + dw, 90f, 90f, true, arcPaint)
                        }
                        WallEdge.LEFT -> {
                            val dx = rx
                            val dy = ry + doff
                            canvas.drawArc(dx - dw, dy, dx + dw, dy + dw * 2f, 270f, 90f, true, arcPaint)
                        }
                        WallEdge.RIGHT -> {
                            val dx = rx + rw
                            val dy = ry + doff
                            canvas.drawArc(dx - dw, dy, dx + dw, dy + dw * 2f, 180f, 90f, true, arcPaint)
                        }
                    }
                }

                // Draw Windows
                for (win in room.windows) {
                    val ww = win.widthMeters * scale
                    val woff = win.offsetMeters * scale
                    val winPaint = Paint().apply {
                        color = Color.rgb(14, 165, 233)
                        style = Paint.Style.STROKE
                        strokeWidth = 2.5f
                    }
                    when (win.wall) {
                        WallEdge.TOP -> canvas.drawLine(rx + woff, ry, rx + woff + ww, ry, winPaint)
                        WallEdge.BOTTOM -> canvas.drawLine(rx + woff, ry + rh, rx + woff + ww, ry + rh, winPaint)
                        WallEdge.LEFT -> canvas.drawLine(rx, ry + woff, rx, ry + woff + ww, winPaint)
                        WallEdge.RIGHT -> canvas.drawLine(rx + rw, ry + woff, rx + rw, ry + woff + ww, winPaint)
                    }
                }
            }

            // Draw Furniture
            for (item in floor.furniture) {
                val fx = originX + item.x * scale
                val fy = originY + item.y * scale
                val fw = item.length * scale
                val fh = item.breadth * scale

                canvas.save()
                canvas.rotate(item.rotationDegrees, fx + fw / 2f, fy + fh / 2f)
                canvas.drawRect(fx, fy, fx + fw, fy + fh, furnitureFillPaint)
                canvas.drawRect(fx, fy, fx + fw, fy + fh, furniturePaint)

                // Simple top-down symbol indications
                if (fw > 30f && fh > 20f) {
                    val label = item.name.take(16)
                    val fnLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(71, 85, 105)
                        textSize = 8f
                        textAlign = Paint.Align.CENTER
                    }
                    canvas.drawText(label, fx + fw / 2f, fy + fh / 2f + 3f, fnLabelPaint)
                }
                canvas.restore()
            }

            // Footer Section
            val footerY = (PAGE_HEIGHT - 35).toFloat()
            canvas.drawLine(40f, footerY - 15f, (PAGE_WIDTH - 40).toFloat(), footerY - 15f, Paint().apply {
                color = Color.rgb(226, 232, 240)
                strokeWidth = 1f
            })

            canvas.drawText(
                "DISCLAIMER: This document is a floor planning diagram for conceptual visualization and spatial layout, and is not a certified structural, architectural, or construction engineering drawing.",
                40f,
                footerY,
                disclaimerPaint
            )

            val pageLabel = "Page ${index + 1} of ${project.floors.size}"
            canvas.drawText(pageLabel, (PAGE_WIDTH - 100).toFloat(), footerY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(100, 116, 139)
                textSize = 9.5f
            })

            pdfDocument.finishPage(page)
        }

        val sanitizedName = project.name.replace("[^a-zA-Z0-9]".toRegex(), "_").ifEmpty { "Plan" }
        val outputFile = File(context.cacheDir, "${sanitizedName}_Hearthplan.pdf")
        FileOutputStream(outputFile).use { out ->
            pdfDocument.writeTo(out)
        }
        pdfDocument.close()

        return outputFile
    }

    /**
     * Creates an Intent to share or save a PDF document using Android's system share sheet.
     */
    fun createPdfShareIntent(context: Context, pdfFile: File, title: String = "Floor Plan PDF"): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, "Here is the high-resolution floor plan PDF exported from Hearthplan.")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, "Save or Send Floor Plan PDF")
    }

    /**
     * Directly launches the Android Share Sheet for the specified PDF file.
     */
    fun shareCanvasPdf(context: Context, pdfFile: File, title: String = "Floor Plan PDF") {
        val chooser = createPdfShareIntent(context, pdfFile, title)
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    /**
     * Captures the current active canvas as a high-resolution PDF and immediately launches the Share Sheet.
     */
    fun captureAndShareCanvas(context: Context, project: Project, activeFloor: Floor): File {
        val pdfFile = captureCanvasToPdf(context, project, activeFloor, isHighResolution = true)
        shareCanvasPdf(context, pdfFile, "${project.name} - ${activeFloor.name} High-Res Floor Plan")
        return pdfFile
    }

    /**
     * Captures the current active floor state of the canvas into a high-resolution (300 DPI) PDF file using PdfDocument API.
     */
    fun captureCanvasToPdf(
        context: Context,
        project: Project,
        activeFloor: Floor,
        isHighResolution: Boolean = true
    ): File {
        val pdfDocument = PdfDocument()

        val pageWidth = if (isHighResolution) PAGE_WIDTH_HIRES else PAGE_WIDTH
        val pageHeight = if (isHighResolution) PAGE_HEIGHT_HIRES else PAGE_HEIGHT
        val resScale = if (isHighResolution) 2.83f else 1.0f

        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        val canvas = page.canvas

        // 1. Paper Background (Warm off-white architectural sheet)
        val bgPaint = Paint().apply { color = Color.rgb(251, 251, 250); style = Paint.Style.FILL }
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat(), bgPaint)

        // Outer sheet border
        val sheetMargin = 36f * resScale
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 1.8f * resScale
        }
        canvas.drawRect(sheetMargin, sheetMargin, pageWidth - sheetMargin, pageHeight - sheetMargin, borderPaint)

        // Title Block Paints
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(37, 99, 235) // Sapphire Blue
            textSize = 13f * resScale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42) // Slate 900
            textSize = 28f * resScale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subheaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 12f * resScale
        }
        val infoRightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 11f * resScale
            textAlign = Paint.Align.RIGHT
        }
        val disclaimerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(148, 163, 184)
            textSize = 8.5f * resScale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
        }

        // Geometry Paints
        val wallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            style = Paint.Style.STROKE
            strokeWidth = 3f * resScale
        }
        val wallErasePaint = Paint().apply {
            color = Color.rgb(251, 251, 250)
            style = Paint.Style.STROKE
            strokeWidth = 3.6f * resScale
        }
        val plotBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(148, 163, 184)
            style = Paint.Style.STROKE
            strokeWidth = 1.5f * resScale
            pathEffect = DashPathEffect(floatArrayOf(8f * resScale, 6f * resScale), 0f)
        }
        val gridLinePaint = Paint().apply {
            color = Color.rgb(238, 242, 246)
            strokeWidth = 0.8f * resScale
        }
        val roomTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 13f * resScale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val roomDimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 10f * resScale
            textAlign = Paint.Align.CENTER
        }
        val furnitureStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85)
            style = Paint.Style.STROKE
            strokeWidth = 1.3f * resScale
        }
        val furnitureFillPaint = Paint().apply {
            color = Color.rgb(248, 250, 252)
            style = Paint.Style.FILL
        }
        val doorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(37, 99, 235)
            style = Paint.Style.STROKE
            strokeWidth = 1.4f * resScale
        }
        val windowPaint = Paint().apply {
            color = Color.rgb(14, 165, 233)
            style = Paint.Style.STROKE
            strokeWidth = 2.2f * resScale
        }

        val dateStr = SimpleDateFormat("MMMM dd, yyyy", Locale.US).format(Date())

        // 2. Title Block Header
        val headerY = sheetMargin + 26f * resScale
        canvas.drawText("HEARTHPLAN ARCHITECTURAL DRAFTING STUDIO", sheetMargin + 20f * resScale, headerY, brandPaint)
        canvas.drawText(project.name.uppercase(), sheetMargin + 20f * resScale, headerY + 32f * resScale, titlePaint)

        val plotDimStr = if (project.isIrregularPlot) {
            "Irregular Plot (Front: ${project.unit.format(project.plotWidth1)}, Rear: ${project.unit.format(project.plotWidth2)}, Left: ${project.unit.format(project.plotLength1)}, Right: ${project.unit.format(project.plotLength2)})"
        } else {
            "Plot: ${project.unit.format(project.plotLength)} × ${project.unit.format(project.plotBreadth)} (${project.unit.formatArea(project.totalPlotAreaSqMeters)})"
        }
        val floorSummaryStr = "${activeFloor.name.uppercase()} (LEVEL ${activeFloor.level + 1}) • $plotDimStr • BUILT-UP: ${project.unit.formatArea(activeFloor.totalFloorAreaSqMeters)}"
        canvas.drawText(floorSummaryStr, sheetMargin + 20f * resScale, headerY + 54f * resScale, subheaderPaint)

        // North Arrow Compass in top right
        val compassCenterX = pageWidth - sheetMargin - 50f * resScale
        val compassCenterY = headerY + 28f * resScale
        drawNorthCompass(canvas, compassCenterX, compassCenterY, 22f * resScale, resScale)

        canvas.drawText("Date: $dateStr", compassCenterX - 45f * resScale, headerY + 16f * resScale, infoRightPaint)
        canvas.drawText("Resolution: 300 DPI Vector Master", compassCenterX - 45f * resScale, headerY + 34f * resScale, infoRightPaint)

        // Header separator line
        val headerBottomY = headerY + 70f * resScale
        canvas.drawLine(
            sheetMargin + 20f * resScale,
            headerBottomY,
            pageWidth - sheetMargin - 20f * resScale,
            headerBottomY,
            Paint().apply { color = Color.rgb(226, 232, 240); strokeWidth = 1f * resScale }
        )

        // 3. Layout Structure: Drawing Canvas + Room Schedule Table
        val footerTopY = pageHeight - sheetMargin - 46f * resScale
        val mainTopY = headerBottomY + 16f * resScale
        val mainHeight = footerTopY - mainTopY

        val hasRooms = activeFloor.rooms.isNotEmpty()
        val scheduleWidth = if (hasRooms) minOf(380f * resScale, (pageWidth - 2 * sheetMargin) * 0.26f) else 0f
        val drawingWidth = (pageWidth - 2 * sheetMargin - 40f * resScale) - scheduleWidth
        val drawingHeight = mainHeight

        val drawingLeft = sheetMargin + 20f * resScale
        val drawingTop = mainTopY

        val maxDimensionX = maxOf(project.plotLength, activeFloor.length, 1f)
        val maxDimensionY = maxOf(project.plotBreadth, activeFloor.breadth, 1f)
        val scale = minOf(drawingWidth / maxDimensionX, drawingHeight / maxDimensionY) * 0.90f

        val originX = drawingLeft + (drawingWidth - maxDimensionX * scale) / 2f
        val originY = drawingTop + (drawingHeight - maxDimensionY * scale) / 2f

        // Grid lines across plot bounds
        val gridStepMeters = 1.0f
        val gridStepPx = gridStepMeters * scale
        if (gridStepPx >= 14f * resScale) {
            val gridEndX = originX + maxDimensionX * scale
            val gridEndY = originY + maxDimensionY * scale
            var gx = originX
            while (gx <= gridEndX) {
                canvas.drawLine(gx, originY, gx, gridEndY, gridLinePaint)
                gx += gridStepPx
            }
            var gy = originY
            while (gy <= gridEndY) {
                canvas.drawLine(originX, gy, gridEndX, gy, gridLinePaint)
                gy += gridStepPx
            }
        }

        // Plot Boundary
        if (project.isIrregularPlot) {
            val poly = Path().apply {
                val pTopLeft = Pair(originX, originY)
                val pTopRight = Pair(originX + project.plotWidth2 * scale, originY)
                val pBottomRight = Pair(originX + project.plotWidth1 * scale, originY + project.plotLength2 * scale)
                val pBottomLeft = Pair(originX, originY + project.plotLength1 * scale)
                moveTo(pTopLeft.first, pTopLeft.second)
                lineTo(pTopRight.first, pTopRight.second)
                lineTo(pBottomRight.first, pBottomRight.second)
                lineTo(pBottomLeft.first, pBottomLeft.second)
                close()
            }
            canvas.drawPath(poly, plotBorderPaint)
        } else {
            val plotRight = originX + project.plotLength * scale
            val plotBottom = originY + project.plotBreadth * scale
            canvas.drawRect(originX, originY, plotRight, plotBottom, plotBorderPaint)
        }

        // Draw Rooms
        for (room in activeFloor.rooms) {
            val rx = originX + room.x * scale
            val ry = originY + room.y * scale
            val rw = room.length * scale
            val rh = room.breadth * scale

            val roomFillColor = try {
                Color.parseColor(room.type.colorHex)
            } catch (_: Exception) {
                Color.rgb(248, 250, 252)
            }
            val roomFillPaint = Paint().apply { color = roomFillColor; style = Paint.Style.FILL }

            canvas.drawRect(rx, ry, rx + rw, ry + rh, roomFillPaint)
            canvas.drawRect(rx, ry, rx + rw, ry + rh, wallPaint)

            // Room Name & Dimensions
            if (rw > 40f * resScale && rh > 26f * resScale) {
                val cx = rx + rw / 2f
                val cy = ry + rh / 2f
                canvas.drawText(room.name, cx, cy - 3f * resScale, roomTitlePaint)
                val dimStr = "${project.unit.format(room.length)} × ${project.unit.format(room.breadth)} (${project.unit.formatArea(room.areaSqMeters)})"
                canvas.drawText(dimStr, cx, cy + 12f * resScale, roomDimPaint)
            }

            // Doors
            for (door in room.doors) {
                val dw = door.widthMeters * scale
                val doff = door.offsetMeters * scale
                when (door.wall) {
                    WallEdge.BOTTOM -> {
                        val dx = rx + doff
                        val dy = ry + rh
                        canvas.drawLine(dx, dy, dx + dw, dy, wallErasePaint)
                        canvas.drawArc(RectF(dx, dy - dw, dx + dw * 2f, dy + dw), 180f, 90f, true, doorPaint)
                    }
                    WallEdge.TOP -> {
                        val dx = rx + doff
                        val dy = ry
                        canvas.drawLine(dx, dy, dx + dw, dy, wallErasePaint)
                        canvas.drawArc(RectF(dx, dy - dw, dx + dw * 2f, dy + dw), 90f, 90f, true, doorPaint)
                    }
                    WallEdge.LEFT -> {
                        val dx = rx
                        val dy = ry + doff
                        canvas.drawLine(dx, dy, dx, dy + dw, wallErasePaint)
                        canvas.drawArc(RectF(dx - dw, dy, dx + dw, dy + dw * 2f), 270f, 90f, true, doorPaint)
                    }
                    WallEdge.RIGHT -> {
                        val dx = rx + rw
                        val dy = ry + doff
                        canvas.drawLine(dx, dy, dx, dy + dw, wallErasePaint)
                        canvas.drawArc(RectF(dx - dw, dy, dx + dw, dy + dw * 2f), 180f, 90f, true, doorPaint)
                    }
                }
            }

            // Windows
            for (win in room.windows) {
                val ww = win.widthMeters * scale
                val woff = win.offsetMeters * scale
                when (win.wall) {
                    WallEdge.TOP -> {
                        canvas.drawLine(rx + woff, ry, rx + woff + ww, ry, wallErasePaint)
                        canvas.drawLine(rx + woff, ry - 1.5f * resScale, rx + woff + ww, ry - 1.5f * resScale, windowPaint)
                        canvas.drawLine(rx + woff, ry + 1.5f * resScale, rx + woff + ww, ry + 1.5f * resScale, windowPaint)
                    }
                    WallEdge.BOTTOM -> {
                        canvas.drawLine(rx + woff, ry + rh, rx + woff + ww, ry + rh, wallErasePaint)
                        canvas.drawLine(rx + woff, ry + rh - 1.5f * resScale, rx + woff + ww, ry + rh - 1.5f * resScale, windowPaint)
                        canvas.drawLine(rx + woff, ry + rh + 1.5f * resScale, rx + woff + ww, ry + rh + 1.5f * resScale, windowPaint)
                    }
                    WallEdge.LEFT -> {
                        canvas.drawLine(rx, ry + woff, rx, ry + woff + ww, wallErasePaint)
                        canvas.drawLine(rx - 1.5f * resScale, ry + woff, rx - 1.5f * resScale, ry + woff + ww, windowPaint)
                        canvas.drawLine(rx + 1.5f * resScale, ry + woff, rx + 1.5f * resScale, ry + woff + ww, windowPaint)
                    }
                    WallEdge.RIGHT -> {
                        canvas.drawLine(rx + rw, ry + woff, rx + rw, ry + woff + ww, wallErasePaint)
                        canvas.drawLine(rx + rw - 1.5f * resScale, ry + woff, rx + rw - 1.5f * resScale, ry + woff + ww, windowPaint)
                        canvas.drawLine(rx + rw + 1.5f * resScale, ry + woff, rx + rw + 1.5f * resScale, ry + woff + ww, windowPaint)
                    }
                }
            }
        }

        // Draw Furniture
        for (item in activeFloor.furniture) {
            val fx = originX + item.x * scale
            val fy = originY + item.y * scale
            val fw = item.length * scale
            val fh = item.breadth * scale

            canvas.save()
            canvas.rotate(item.rotationDegrees, fx + fw / 2f, fy + fh / 2f)

            canvas.drawRoundRect(RectF(fx, fy, fx + fw, fy + fh), 4f * resScale, 4f * resScale, furnitureFillPaint)
            canvas.drawRoundRect(RectF(fx, fy, fx + fw, fy + fh), 4f * resScale, 4f * resScale, furnitureStrokePaint)

            drawFurnitureSymbol(canvas, item, fx, fy, fw, fh, resScale)

            if (fw > 30f * resScale && fh > 20f * resScale) {
                val label = item.name.take(16)
                val fnLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(71, 85, 105)
                    textSize = 8.5f * resScale
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(label, fx + fw / 2f, fy + fh / 2f + 3f * resScale, fnLabelPaint)
            }
            canvas.restore()
        }

        // Draw Room Schedule on right side
        if (scheduleWidth > 0f) {
            val schedLeft = pageWidth - sheetMargin - scheduleWidth
            val schedTop = mainTopY
            drawRoomScheduleTable(canvas, activeFloor, project.unit, schedLeft, schedTop, scheduleWidth, resScale)
        }

        // 4. Footer Section
        canvas.drawLine(
            sheetMargin + 20f * resScale,
            footerTopY,
            pageWidth - sheetMargin - 20f * resScale,
            footerTopY,
            Paint().apply { color = Color.rgb(226, 232, 240); strokeWidth = 1f * resScale }
        )

        drawScaleBar(canvas, sheetMargin + 20f * resScale, footerTopY + 20f * resScale, scale, project.unit, resScale)

        val disclaimerY = footerTopY + 34f * resScale
        canvas.drawText(
            "DISCLAIMER: Conceptual spatial planning diagram generated by Hearthplan. Not a certified structural, civil, or architectural engineering document.",
            sheetMargin + 20f * resScale,
            disclaimerY,
            disclaimerPaint
        )

        canvas.drawText(
            "Sheet 1 of 1 • High-Resolution Vector Export (300 DPI)",
            pageWidth - sheetMargin - 20f * resScale,
            disclaimerY,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(100, 116, 139)
                textSize = 9.5f * resScale
                textAlign = Paint.Align.RIGHT
            }
        )

        pdfDocument.finishPage(page)

        val sanitizedProject = project.name.replace("[^a-zA-Z0-9]".toRegex(), "_").ifEmpty { "Plan" }
        val sanitizedFloor = activeFloor.name.replace("[^a-zA-Z0-9]".toRegex(), "_").ifEmpty { "Floor" }
        val outputFile = File(context.cacheDir, "${sanitizedProject}_${sanitizedFloor}_HiRes_Canvas.pdf")
        FileOutputStream(outputFile).use { out ->
            pdfDocument.writeTo(out)
        }
        pdfDocument.close()

        return outputFile
    }

    private fun drawNorthCompass(canvas: Canvas, cx: Float, cy: Float, radius: Float, resScale: Float) {
        val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            style = Paint.Style.STROKE
            strokeWidth = 1.2f * resScale
        }
        val arrowFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            style = Paint.Style.FILL
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 9f * resScale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        canvas.drawCircle(cx, cy, radius, circlePaint)

        // North Arrow Path (pointed tip up)
        val arrowPath = Path().apply {
            moveTo(cx, cy - radius * 0.85f)
            lineTo(cx + radius * 0.4f, cy + radius * 0.4f)
            lineTo(cx, cy + radius * 0.15f)
            close()
        }
        canvas.drawPath(arrowPath, arrowFillPaint)

        val arrowLeftPath = Path().apply {
            moveTo(cx, cy - radius * 0.85f)
            lineTo(cx - radius * 0.4f, cy + radius * 0.4f)
            lineTo(cx, cy + radius * 0.15f)
            close()
        }
        val arrowLeftStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            style = Paint.Style.STROKE
            strokeWidth = 1f * resScale
        }
        canvas.drawPath(arrowLeftPath, arrowLeftStrokePaint)

        canvas.drawText("N", cx, cy - radius - 3f * resScale, textPaint)
    }

    private fun drawScaleBar(
        canvas: Canvas,
        x: Float,
        y: Float,
        scale: Float,
        unit: MeasurementUnit,
        resScale: Float
    ) {
        val barUnit = if (unit == MeasurementUnit.FEET) 5f else 1f // 5ft or 1m segments
        val segmentPx = barUnit * scale
        if (segmentPx < 10f * resScale) return

        val barHeight = 4.5f * resScale
        val blackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(15, 23, 42); style = Paint.Style.FILL }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            style = Paint.Style.STROKE
            strokeWidth = 1f * resScale
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 8.5f * resScale
            textAlign = Paint.Align.CENTER
        }

        // 3 segments: 0, 1 unit, 2 units, 3 units
        for (i in 0 until 3) {
            val sx = x + i * segmentPx
            if (i % 2 == 0) {
                canvas.drawRect(sx, y, sx + segmentPx, y + barHeight, blackPaint)
            } else {
                canvas.drawRect(sx, y, sx + segmentPx, y + barHeight, borderPaint)
            }
            canvas.drawText("${(i * barUnit).toInt()}", sx, y - 3f * resScale, labelPaint)
        }
        val endX = x + 3 * segmentPx
        canvas.drawText("${(3 * barUnit).toInt()} ${unit.symbol}", endX, y - 3f * resScale, labelPaint)
    }

    private fun drawRoomScheduleTable(
        canvas: Canvas,
        floor: Floor,
        unit: MeasurementUnit,
        left: Float,
        top: Float,
        width: Float,
        resScale: Float
    ) {
        val bgPaint = Paint().apply { color = Color.rgb(248, 250, 252); style = Paint.Style.FILL }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            style = Paint.Style.STROKE
            strokeWidth = 1f * resScale
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 11.5f * resScale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val colHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 9f * resScale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val rowTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85)
            textSize = 9.5f * resScale
        }
        val rowBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 9.5f * resScale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val rowHeight = 22f * resScale
        val totalRows = floor.rooms.size + 2
        val tableHeight = 34f * resScale + totalRows * rowHeight

        canvas.drawRoundRect(RectF(left, top, left + width, top + tableHeight), 8f * resScale, 8f * resScale, bgPaint)
        canvas.drawRoundRect(RectF(left, top, left + width, top + tableHeight), 8f * resScale, 8f * resScale, borderPaint)

        // Title
        canvas.drawText("ROOM SCHEDULE & SPECIFICATIONS", left + 12f * resScale, top + 20f * resScale, titlePaint)

        // Column Headers
        val headerY = top + 34f * resScale
        canvas.drawLine(left + 10f * resScale, headerY - 2f * resScale, left + width - 10f * resScale, headerY - 2f * resScale, borderPaint)
        canvas.drawText("ROOM", left + 14f * resScale, headerY + 12f * resScale, colHeaderPaint)
        canvas.drawText("DIMS (W×D)", left + width * 0.48f, headerY + 12f * resScale, colHeaderPaint)
        canvas.drawText("AREA", left + width - 14f * resScale, headerY + 12f * resScale, Paint(colHeaderPaint).apply { textAlign = Paint.Align.RIGHT })

        var curY = headerY + 16f * resScale + rowHeight
        for (room in floor.rooms.take(12)) {
            canvas.drawText(room.name.take(14), left + 14f * resScale, curY, rowTextPaint)
            val dims = "${unit.format(room.length)} × ${unit.format(room.breadth)}"
            canvas.drawText(dims, left + width * 0.48f, curY, rowTextPaint)
            val area = unit.formatArea(room.areaSqMeters)
            canvas.drawText(area, left + width - 14f * resScale, curY, Paint(rowTextPaint).apply { textAlign = Paint.Align.RIGHT })
            curY += rowHeight
        }

        // Summary Divider
        canvas.drawLine(left + 10f * resScale, curY - 14f * resScale, left + width - 10f * resScale, curY - 14f * resScale, borderPaint)
        canvas.drawText("Total Built-Up Area", left + 14f * resScale, curY, rowBoldPaint)
        canvas.drawText(unit.formatArea(floor.totalFloorAreaSqMeters), left + width - 14f * resScale, curY, Paint(rowBoldPaint).apply { textAlign = Paint.Align.RIGHT })
    }

    private fun drawFurnitureSymbol(
        canvas: Canvas,
        item: FurnitureItem,
        fx: Float,
        fy: Float,
        fw: Float,
        fh: Float,
        resScale: Float
    ) {
        val detailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            style = Paint.Style.STROKE
            strokeWidth = 1f * resScale
        }
        val fillPaint = Paint().apply {
            color = Color.rgb(241, 245, 249)
            style = Paint.Style.FILL
        }

        when (item.category) {
            FurnitureCategory.BEDS -> {
                val headH = fh * 0.14f
                canvas.drawRect(RectF(fx, fy, fx + fw, fy + headH), detailPaint)
                val pw = fw * 0.35f
                val ph = fh * 0.22f
                val py = fy + headH + 2f * resScale
                canvas.drawRoundRect(RectF(fx + fw * 0.1f, py, fx + fw * 0.1f + pw, py + ph), 3f * resScale, 3f * resScale, fillPaint)
                canvas.drawRoundRect(RectF(fx + fw * 0.1f, py, fx + fw * 0.1f + pw, py + ph), 3f * resScale, 3f * resScale, detailPaint)
                canvas.drawRoundRect(RectF(fx + fw * 0.55f, py, fx + fw * 0.55f + pw, py + ph), 3f * resScale, 3f * resScale, fillPaint)
                canvas.drawRoundRect(RectF(fx + fw * 0.55f, py, fx + fw * 0.55f + pw, py + ph), 3f * resScale, 3f * resScale, detailPaint)
            }
            FurnitureCategory.SOFAS_CHAIRS -> {
                val armW = fw * 0.15f
                val backH = fh * 0.22f
                canvas.drawRect(RectF(fx, fy, fx + armW, fy + fh), detailPaint)
                canvas.drawRect(RectF(fx + fw - armW, fy, fx + fw, fy + fh), detailPaint)
                canvas.drawRect(RectF(fx + armW, fy, fx + fw - armW, fy + backH), detailPaint)
            }
            FurnitureCategory.TABLES_DESKS -> {
                val inset = minOf(fw, fh) * 0.08f
                canvas.drawRect(RectF(fx + inset, fy + inset, fx + fw - inset, fy + fh - inset), detailPaint)
            }
            FurnitureCategory.BATHROOM -> {
                val inset = minOf(fw, fh) * 0.12f
                canvas.drawOval(RectF(fx + inset, fy + inset, fx + fw - inset, fy + fh - inset), detailPaint)
            }
            FurnitureCategory.KITCHEN -> {
                val r = minOf(fw, fh) * 0.22f
                canvas.drawCircle(fx + fw * 0.35f, fy + fh * 0.5f, r, detailPaint)
                canvas.drawCircle(fx + fw * 0.65f, fy + fh * 0.5f, r, detailPaint)
            }
            else -> {}
        }
    }
}

