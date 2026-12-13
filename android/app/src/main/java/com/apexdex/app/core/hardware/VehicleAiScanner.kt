package com.apexdex.app.core.hardware

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.apexdex.app.data.model.ContentCategory
import com.apexdex.app.data.model.VehicleIdentificationResult
import com.apexdex.app.data.model.VehicleRarity
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume

data class VehicleVisualScanData(
    val labels: List<String> = emptyList(),
    val ocrTokens: List<String> = emptyList()
)

data class CatalogVehicleOption(
    val make: String,
    val model: String,
    val year: Int,
    val category: ContentCategory,
    val rarity: VehicleRarity,
    val identityTokens: List<String>
) {
    val displayName: String get() = "$make $model"
}

interface VehicleLabelExtractor {
    suspend fun extractLabels(localImagePath: String): List<String>

    suspend fun extractVisualData(localImagePath: String): VehicleVisualScanData =
        VehicleVisualScanData(labels = extractLabels(localImagePath), ocrTokens = emptyList())

    suspend fun prepareImageForUpload(localImagePath: String): File? =
        File(localImagePath).takeIf { it.exists() }
}

class VehicleAiScanner(
    private val context: Context
) : VehicleLabelExtractor {

    override suspend fun extractLabels(localImagePath: String): List<String> =
        extractVisualData(localImagePath).labels

    override suspend fun prepareImageForUpload(localImagePath: String): File? =
        withContext(Dispatchers.IO) {
            val source = File(localImagePath)
            if (!source.exists()) return@withContext null
            runCatching {
                val maxDimension = 1024
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(source.absolutePath, bounds)
                var inSampleSize = 1
                while (bounds.outWidth / inSampleSize > maxDimension * 2 ||
                    bounds.outHeight / inSampleSize > maxDimension * 2
                ) {
                    inSampleSize *= 2
                }
                val decoded = BitmapFactory.decodeFile(
                    source.absolutePath,
                    BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
                ) ?: return@runCatching source

                val w = decoded.width
                val h = decoded.height
                val scaled = if (w > maxDimension || h > maxDimension) {
                    val ratio = minOf(maxDimension.toFloat() / w, maxDimension.toFloat() / h)
                    Bitmap.createScaledBitmap(
                        decoded,
                        (w * ratio).toInt().coerceAtLeast(1),
                        (h * ratio).toInt().coerceAtLeast(1),
                        true
                    ).also { if (it !== decoded) decoded.recycle() }
                } else {
                    decoded
                }

                val outFile = File(context.cacheDir, "apexdex_ai_upload.jpg")
                FileOutputStream(outFile).use { fos ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 85, fos)
                }
                scaled.recycle()
                outFile
            }.getOrElse { source }
        }

    override suspend fun extractVisualData(localImagePath: String): VehicleVisualScanData =
        withContext(Dispatchers.IO) {
            val file = File(localImagePath)
            if (!file.exists()) return@withContext VehicleVisualScanData()

            runCatching {
                val image = InputImage.fromFilePath(context.applicationContext, Uri.fromFile(file))
                coroutineScope {
                    val labelsDeferred = async { runImageLabeling(image) }
                    val ocrDeferred = async { runTextRecognition(image) }
                    VehicleVisualScanData(
                        labels = labelsDeferred.await(),
                        ocrTokens = ocrDeferred.await()
                    )
                }
            }.getOrDefault(VehicleVisualScanData())
        }

    private suspend fun runImageLabeling(image: InputImage): List<String> =
        suspendCancellableCoroutine { cont ->
            val labeler = ImageLabeling.getClient(
                ImageLabelerOptions.Builder()
                    .setConfidenceThreshold(0.45f)
                    .build()
            )
            labeler.process(image)
                .addOnSuccessListener { labels ->
                    val extracted = labels
                        .sortedByDescending { it.confidence }
                        .map { it.text }
                        .take(10)
                    labeler.close()
                    if (cont.isActive) cont.resume(extracted)
                }
                .addOnFailureListener {
                    labeler.close()
                    if (cont.isActive) cont.resume(emptyList())
                }
                .addOnCanceledListener {
                    labeler.close()
                    if (cont.isActive) cont.resume(emptyList())
                }
        }

    private suspend fun runTextRecognition(image: InputImage): List<String> =
        suspendCancellableCoroutine { cont ->
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    val tokens = buildList {
                        visionText.textBlocks.forEach { block ->
                            block.lines.forEach { line ->
                                val cleanLine = line.text.trim()
                                if (cleanLine.length in 2..40) add(cleanLine)
                                line.elements.forEach { elem ->
                                    val tok = elem.text.trim()
                                    if (tok.length in 2..20) add(tok)
                                }
                            }
                        }
                    }.distinct().take(20)
                    recognizer.close()
                    if (cont.isActive) cont.resume(tokens)
                }
                .addOnFailureListener {
                    recognizer.close()
                    if (cont.isActive) cont.resume(emptyList())
                }
                .addOnCanceledListener {
                    recognizer.close()
                    if (cont.isActive) cont.resume(emptyList())
                }
        }

    companion object {
        val offlineCatalog: List<CatalogVehicleOption> = listOf(
            // Carros
            CatalogVehicleOption(
                "Porsche", "911 GT3 RS", 2024, ContentCategory.CAR_SPOTTING, VehicleRarity.LEGENDARY,
                listOf("porsche", "gt3 rs", "gt3", "911 gt3", "gt2 rs", "carrera gt")
            ),
            CatalogVehicleOption(
                "Porsche", "911 Carrera", 2023, ContentCategory.CAR_SPOTTING, VehicleRarity.EPIC,
                listOf("porsche", "911", "carrera", "taycan", "cayman", "boxster", "turbo s")
            ),
            CatalogVehicleOption(
                "Ferrari", "F40", 1990, ContentCategory.CAR_SPOTTING, VehicleRarity.LEGENDARY,
                listOf("ferrari", "f40", "laferrari", "enzo", "sf90", "812", "488", "296", "f8", "pista")
            ),
            CatalogVehicleOption(
                "Lamborghini", "Huracán STO", 2023, ContentCategory.CAR_SPOTTING, VehicleRarity.LEGENDARY,
                listOf("lamborghini", "huracan", "huracán", "aventador", "revuelto", "gallardo", "sto", "svj")
            ),
            CatalogVehicleOption(
                "McLaren", "720S", 2022, ContentCategory.CAR_SPOTTING, VehicleRarity.LEGENDARY,
                listOf("mclaren", "720s", "765lt", "p1", "senna", "570s", "600lt", "artura")
            ),
            CatalogVehicleOption(
                "BMW", "M3 Competition", 2024, ContentCategory.CAR_SPOTTING, VehicleRarity.EPIC,
                listOf("bmw m", "m3", "m4", "m2", "m5", "m8", "competition", "csl")
            ),
            CatalogVehicleOption(
                "Mercedes-AMG", "GT R", 2023, ContentCategory.CAR_SPOTTING, VehicleRarity.EPIC,
                listOf("mercedes-amg", "amg", "c63", "e63", "a45", "gt r", "sls", "mercedes")
            ),
            CatalogVehicleOption(
                "Audi", "RS6 Avant", 2024, ContentCategory.CAR_SPOTTING, VehicleRarity.EPIC,
                listOf("audi rs", "rs6", "rs3", "rs4", "rs5", "rs7", "r8", "quattro", "audi")
            ),
            CatalogVehicleOption(
                "Nissan", "GT-R Nismo", 2023, ContentCategory.CAR_SPOTTING, VehicleRarity.EPIC,
                listOf("nissan", "gt-r", "gtr", "nismo", "skyline", "r34", "r35", "350z", "370z")
            ),
            CatalogVehicleOption(
                "Toyota", "GR Supra", 2023, ContentCategory.CAR_SPOTTING, VehicleRarity.EPIC,
                listOf("toyota", "supra", "gr supra", "gr yaris", "gr86", "ae86")
            ),
            CatalogVehicleOption(
                "Honda", "Civic Type R", 2023, ContentCategory.CAR_SPOTTING, VehicleRarity.RARE,
                listOf("honda", "type r", "type-r", "civic", "s2000", "nsx", "integra", "vtec")
            ),
            CatalogVehicleOption(
                "Mazda", "MX-5 Miata", 2022, ContentCategory.CAR_SPOTTING, VehicleRarity.RARE,
                listOf("mazda", "mx-5", "mx5", "miata", "rx-7", "rx7")
            ),
            CatalogVehicleOption(
                "Ford", "Mustang GT", 2023, ContentCategory.CAR_SPOTTING, VehicleRarity.RARE,
                listOf("ford", "mustang", "shelby", "gt500", "focus rs", "fiesta st")
            ),
            CatalogVehicleOption(
                "Volkswagen", "Golf GTI Clubsport", 2023, ContentCategory.CAR_SPOTTING, VehicleRarity.RARE,
                listOf("volkswagen", "vw", "golf", "gti", "golf r", "clubsport")
            ),
            CatalogVehicleOption(
                "Subaru", "Impreza WRX STI", 2021, ContentCategory.CAR_SPOTTING, VehicleRarity.RARE,
                listOf("subaru", "impreza", "wrx", "sti", "brz")
            ),
            CatalogVehicleOption(
                "Renault", "Clio RS", 2021, ContentCategory.CAR_SPOTTING, VehicleRarity.COMMON,
                listOf("renault", "clio", "megane", "mégane", "alpine")
            ),
            // Motas
            CatalogVehicleOption(
                "Ducati", "Panigale V4 R", 2024, ContentCategory.MOTO_SPOTTING, VehicleRarity.LEGENDARY,
                listOf("ducati", "panigale", "v4", "v4r", "v4s", "streetfighter", "multistrada", "monster")
            ),
            CatalogVehicleOption(
                "MV Agusta", "Superveloce 800", 2023, ContentCategory.MOTO_SPOTTING, VehicleRarity.LEGENDARY,
                listOf("mv agusta", "superveloce", "brutale", "f4", "dragster")
            ),
            CatalogVehicleOption(
                "Yamaha", "YZF-R1M", 2024, ContentCategory.MOTO_SPOTTING, VehicleRarity.EPIC,
                listOf("yamaha", "r1", "r1m", "yzf-r1", "yzf", "r6", "r7")
            ),
            CatalogVehicleOption(
                "BMW Motorrad", "S 1000 RR", 2024, ContentCategory.MOTO_SPOTTING, VehicleRarity.EPIC,
                listOf("bmw motorrad", "s1000rr", "s 1000 rr", "s1000", "m1000rr", "r1250gs", "bmw")
            ),
            CatalogVehicleOption(
                "Kawasaki", "Ninja H2", 2023, ContentCategory.MOTO_SPOTTING, VehicleRarity.EPIC,
                listOf("kawasaki", "ninja", "h2", "zx-10r", "zx10r", "zx-6r", "z900")
            ),
            CatalogVehicleOption(
                "Aprilia", "RSV4 Factory", 2024, ContentCategory.MOTO_SPOTTING, VehicleRarity.EPIC,
                listOf("aprilia", "rsv4", "tuono", "rs 660", "rs660")
            ),
            CatalogVehicleOption(
                "Yamaha", "MT-07", 2023, ContentCategory.MOTO_SPOTTING, VehicleRarity.RARE,
                listOf("mt-07", "mt07", "mt-09", "mt09", "tracer", "tenere", "ténéré")
            ),
            CatalogVehicleOption(
                "Triumph", "Street Triple 765 RS", 2023, ContentCategory.MOTO_SPOTTING, VehicleRarity.RARE,
                listOf("triumph", "street triple", "speed triple", "daytona", "bonneville", "tiger")
            ),
            CatalogVehicleOption(
                "Honda", "CBR1000RR-R Fireblade", 2023, ContentCategory.MOTO_SPOTTING, VehicleRarity.EPIC,
                listOf("fireblade", "cbr1000", "cbr600", "cbr", "africa twin")
            ),
            CatalogVehicleOption(
                "Honda", "CB500F", 2022, ContentCategory.MOTO_SPOTTING, VehicleRarity.COMMON,
                listOf("honda", "cb500", "cb650", "hornet", "pcx", "forza")
            )
        )

        fun searchCatalog(query: String, category: ContentCategory): List<CatalogVehicleOption> {
            val target = if (category == ContentCategory.MOTO_SPOTTING) {
                ContentCategory.MOTO_SPOTTING
            } else {
                ContentCategory.CAR_SPOTTING
            }
            val q = query.trim().lowercase()
            val pool = offlineCatalog.filter { it.category == target }
            if (q.isEmpty()) return pool.take(6)
            return pool.filter { entry ->
                entry.make.lowercase().contains(q) ||
                    entry.model.lowercase().contains(q) ||
                    entry.displayName.lowercase().contains(q) ||
                    entry.identityTokens.any { it.contains(q) }
            }.take(6)
        }

        private fun containsWordToken(corpus: String, token: String): Boolean {
            val escaped = Regex.escape(token.lowercase())
            val regex = Regex("(?<![a-z0-9])$escaped(?![a-z0-9])")
            return regex.containsMatchIn(corpus)
        }

        fun identifyOfflineFallback(
            labels: List<String>,
            ocrText: List<String> = emptyList(),
            hint: String? = null,
            category: ContentCategory
        ): VehicleIdentificationResult {
            val target = if (category == ContentCategory.MOTO_SPOTTING) {
                ContentCategory.MOTO_SPOTTING
            } else {
                ContentCategory.CAR_SPOTTING
            }
            val normalizedLabels = labels.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
            val normalizedOcr = ocrText.map { it.trim() }.filter { it.isNotEmpty() }
            val identityCorpus = (
                normalizedOcr.map { it.lowercase() } +
                    listOfNotNull(hint?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }) +
                    normalizedLabels
                ).joinToString(" ")
            val visualCorpus = normalizedLabels.joinToString(" ")

            val candidates = offlineCatalog.filter { it.category == target }
            var best: CatalogVehicleOption? = null
            var bestScore = 0.0
            var bestMatches = emptyList<String>()

            for (entry in candidates) {
                var score = 0.0
                val matches = mutableListOf<String>()
                if (containsWordToken(identityCorpus, entry.make.lowercase())) {
                    score += 6.0
                    matches += entry.make
                }
                if (containsWordToken(identityCorpus, entry.model.lowercase())) {
                    score += 9.0
                    matches += entry.model
                }
                for (tok in entry.identityTokens) {
                    if (containsWordToken(identityCorpus, tok)) {
                        score += if (tok.contains(" ") || tok.length >= 4) 6.0 else 4.5
                        if (matches.none { it.equals(tok, ignoreCase = true) }) {
                            matches += tok
                        }
                    }
                }
                if (score > bestScore) {
                    bestScore = score
                    best = entry
                    bestMatches = matches
                }
            }

            // Regra de honestidade: só devolve marca/modelo se houve correspondência real
            if (best != null && bestScore >= 4.5) {
                val confidence = (0.74 + bestScore.coerceAtMost(15.0) * 0.015).coerceAtMost(0.97)
                return VehicleIdentificationResult(
                    vehicleMake = best.make,
                    vehicleModel = best.model,
                    vehicleYear = best.year,
                    rarity = best.rarity,
                    confidence = confidence,
                    isExactMatch = true,
                    detectedTypeLabel = if (target == ContentCategory.MOTO_SPOTTING) "Motociclo" else "Automóvel",
                    ocrTextDetected = normalizedOcr.take(6),
                    matchedLabels = bestMatches.take(5),
                    notes = "Identificado em modo offline (OCR/catálogo Pokédex).",
                    source = "local_fallback"
                )
            }

            // Sem emblema/marca legível: devolve apenas categoria visual honesta + raridade estimada
            val isMoto = target == ContentCategory.MOTO_SPOTTING ||
                listOf("motorcycle", "motorbike", "superbike", "scooter").any { containsWordToken(visualCorpus, it) }

            val (detectedType, estimatedRarity) = if (isMoto) {
                if (listOf("racing", "superbike", "sportbike", "motorsport").any { visualCorpus.contains(it) }) {
                    "Motociclo Desportivo" to VehicleRarity.RARE
                } else {
                    "Motociclo" to VehicleRarity.COMMON
                }
            } else {
                when {
                    listOf("supercar", "race car", "formula", "spoiler").any { visualCorpus.contains(it) } ->
                        "Automóvel Superdesportivo" to VehicleRarity.EPIC
                    listOf("sports car", "coupe", "convertible", "roadster", "classic", "vintage").any { visualCorpus.contains(it) } ->
                        "Automóvel Desportivo" to VehicleRarity.RARE
                    else -> "Automóvel" to VehicleRarity.COMMON
                }
            }

            return VehicleIdentificationResult(
                vehicleMake = null,
                vehicleModel = null,
                vehicleYear = null,
                rarity = estimatedRarity,
                confidence = 0.55,
                isExactMatch = false,
                detectedTypeLabel = detectedType,
                ocrTextDetected = normalizedOcr.take(6),
                matchedLabels = normalizedLabels.take(4),
                notes = "Modo offline ativo — confirma a marca/modelo no catálogo abaixo.",
                source = "local_fallback"
            )
        }
    }
}
