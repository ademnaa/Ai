package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.local.UserProgressData
import com.example.data.model.PrayerCalcMethod
import com.example.data.model.PrayerCitiesCatalog
import com.example.data.model.PrayerTimeEntry
import com.example.data.model.TasbihCatalog
import com.example.data.model.WorshipLogic
import com.example.data.network.OnlinePrayerResult
import com.example.ui.components.IslamicStarRosetteIcon
import com.example.ui.components.TasbihLatticeRing
import com.example.ui.components.drawIslamicMandalaRosette
import com.example.ui.components.toArabicDigits
import com.example.ui.theme.AmiriFontFamily
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs

private enum class WorshipSection(val label: String) {
    PRAYERS("المواقيت"),
    REMINDERS("التنبيهات"),
    QIBLA("القبلة"),
    TASBIH("السبحة")
}

@Composable
fun WorshipScreen(
    progress: UserProgressData,
    onlinePrayerTimes: OnlinePrayerResult?,
    isRefreshingPrayers: Boolean,
    prayerSyncMessage: String?,
    onRefreshOnlinePrayers: (Double?, Double?) -> Unit,
    onTogglePrayerDone: (String) -> Unit,
    onSelectCity: (String) -> Unit,
    onSelectCalcMethod: (String) -> Unit,
    onTogglePrayerNotif: (Boolean) -> Unit,
    onUpdateMorningAzkar: (Boolean, Int?, Int?) -> Unit,
    onUpdateEveningAzkar: (Boolean, Int?, Int?) -> Unit,
    onUpdateWirdReminder: (Boolean, Int?, Int?) -> Unit,
    onSendTestNotification: () -> Unit,
    onIncrementTasbih: () -> Unit,
    onResetTasbihCycle: () -> Unit,
    onSelectTasbihPreset: (String) -> Unit,
    onSelectTasbihTarget: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSection by remember { mutableStateOf(WorshipSection.PRAYERS) }
    var showCityPicker by remember { mutableStateOf(false) }
    var showMethodPicker by remember { mutableStateOf(false) }
    var gpsCoordinates by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var gpsStatusNote by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    val selectedCity = remember(progress.selectedCityId) {
        PrayerCitiesCatalog.findById(progress.selectedCityId)
    }
    val calcMethod = remember(progress.prayerCalcMethodId) {
        PrayerCalcMethod.fromId(progress.prayerCalcMethodId)
    }

    val effectiveLat = gpsCoordinates?.first ?: selectedCity.latitude
    val effectiveLng = gpsCoordinates?.second ?: selectedCity.longitude
    val effectiveTz = if (gpsCoordinates != null) TimeZone.getDefault().id else selectedCity.timeZoneId
    val displayLocationName = if (gpsCoordinates != null) "موقعي الحالي (GPS)" else selectedCity.nameArabic

    val astronomicalSchedule = remember(effectiveLat, effectiveLng, effectiveTz, calcMethod) {
        WorshipLogic.calculatePrayerTimes(
            lat = effectiveLat,
            lng = effectiveLng,
            timeZoneId = effectiveTz,
            method = calcMethod
        )
    }
    val activeEntries = onlinePrayerTimes?.entries?.takeIf { it.isNotEmpty() } ?: astronomicalSchedule.entries
    val isLiveOnline = onlinePrayerTimes != null

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            val loc = readLastKnownCoordinates(context)
            if (loc != null) {
                gpsCoordinates = loc
                gpsStatusNote = "تم تحديد إحداثياتك وتحديث المواقيت"
                onRefreshOnlinePrayers(loc.first, loc.second)
            } else {
                gpsStatusNote = "تعذّر جلب الموقع الآن، اختر ولايتك من القائمة"
            }
        } else {
            gpsStatusNote = "تم رفض إذن الموقع، اختر ولايتك يدوياً"
        }
    }

    val onRequestGps: () -> Unit = {
        val hasFine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            val loc = readLastKnownCoordinates(context)
            if (loc != null) {
                gpsCoordinates = loc
                gpsStatusNote = "تم تحديث الموقع بنجاح"
                onRefreshOnlinePrayers(loc.first, loc.second)
            } else {
                gpsStatusNote = "فعّل خدمة الموقع (GPS) أو اختر ولايتك"
            }
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("worship_screen")
    ) {
        // Luxury Header with Gold Star Emblem + Pill-Segmented Tabs
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IslamicStarRosetteIcon(
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(26.dp)
                )
                Text(
                    text = "العبادة والتنبيهات",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (activeSection == WorshipSection.REMINDERS) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                WorshipSection.entries.forEach { section ->
                    val selected = activeSection == section
                    val fg by animateColorAsState(
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        label = "worship_seg_fg"
                    )
                    val bar by animateColorAsState(
                        if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                        label = "worship_seg_bar"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f)
                                else Color.Transparent
                            )
                            .then(
                                if (selected) {
                                    Modifier.border(
                                        1.dp,
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                        RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
                                    )
                                } else Modifier
                            )
                            .clickable { activeSection = section }
                            .testTag("worship_tab_${section.name.lowercase()}"),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = section.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                            ),
                            color = fg,
                            maxLines = 1
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                                .background(bar)
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant)
            )
        }

        when (activeSection) {
            WorshipSection.PRAYERS -> {
                PrayerTimesTab(
                    locationName = displayLocationName,
                    method = calcMethod,
                    entries = activeEntries,
                    hijriOverride = onlinePrayerTimes?.hijriArabic?.takeIf { it.isNotBlank() },
                    isLiveOnline = isLiveOnline,
                    isRefreshing = isRefreshingPrayers,
                    syncMessage = prayerSyncMessage,
                    completedToday = progress.prayersCompletedToday,
                    gpsNote = gpsStatusNote,
                    onRefreshOnline = {
                        onRefreshOnlinePrayers(gpsCoordinates?.first, gpsCoordinates?.second)
                    },
                    onRequestGps = onRequestGps,
                    onOpenCityPicker = { showCityPicker = true },
                    onOpenMethodPicker = { showMethodPicker = true },
                    onTogglePrayerDone = onTogglePrayerDone
                )
            }

            WorshipSection.REMINDERS -> {
                RemindersTab(
                    progress = progress,
                    cityName = displayLocationName,
                    onTogglePrayerNotif = onTogglePrayerNotif,
                    onUpdateMorningAzkar = onUpdateMorningAzkar,
                    onUpdateEveningAzkar = onUpdateEveningAzkar,
                    onUpdateWirdReminder = onUpdateWirdReminder,
                    onSendTestNotification = onSendTestNotification
                )
            }

            WorshipSection.QIBLA -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        QiblaCompassCard(
                            cityName = displayLocationName,
                            qiblaBearingDegrees = astronomicalSchedule.qiblaBearingDegrees
                        )
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onRequestGps,
                                shape = CircleShape,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("qibla_gps_button")
                            ) {
                                Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("موقعي (GPS)")
                            }
                            OutlinedButton(
                                onClick = { showCityPicker = true },
                                shape = CircleShape,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("qibla_city_button")
                            ) {
                                Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("اختيار الولاية")
                            }
                        }
                    }
                }
            }

            WorshipSection.TASBIH -> {
                TasbihTab(
                    progress = progress,
                    onIncrement = onIncrementTasbih,
                    onResetCycle = onResetTasbihCycle,
                    onSelectPreset = onSelectTasbihPreset,
                    onSelectTarget = onSelectTasbihTarget
                )
            }
        }
    }

    if (showCityPicker) {
        CityPickerSheet(
            selectedCityId = if (gpsCoordinates == null) progress.selectedCityId else "",
            onCitySelected = { cityId ->
                gpsCoordinates = null
                gpsStatusNote = null
                onSelectCity(cityId)
                showCityPicker = false
            },
            onDismiss = { showCityPicker = false }
        )
    }

    if (showMethodPicker) {
        MethodPickerSheet(
            selectedMethodId = progress.prayerCalcMethodId,
            onMethodSelected = { methodId ->
                onSelectCalcMethod(methodId)
                showMethodPicker = false
            },
            onDismiss = { showMethodPicker = false }
        )
    }
}

@Composable
private fun PrayerTimesTab(
    locationName: String,
    method: PrayerCalcMethod,
    entries: List<PrayerTimeEntry>,
    hijriOverride: String?,
    isLiveOnline: Boolean,
    isRefreshing: Boolean,
    syncMessage: String?,
    completedToday: Set<String>,
    gpsNote: String?,
    onRefreshOnline: () -> Unit,
    onRequestGps: () -> Unit,
    onOpenCityPicker: () -> Unit,
    onOpenMethodPicker: () -> Unit,
    onTogglePrayerDone: (String) -> Unit
) {
    var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            tick = System.currentTimeMillis()
        }
    }

    val hijriDate = remember(tick, hijriOverride) {
        hijriOverride ?: WorshipLogic.currentHijriDateArabic()
    }
    val nowMinutes = remember(tick) {
        val cal = Calendar.getInstance()
        cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    val nextPrayerInfo = remember(entries, nowMinutes) {
        val upcoming = entries.firstOrNull { it.totalMinutes > nowMinutes }
        if (upcoming != null) {
            upcoming to (upcoming.totalMinutes - nowMinutes)
        } else {
            val fajr = entries.firstOrNull()
            if (fajr != null) fajr to ((24 * 60 - nowMinutes) + fajr.totalMinutes) else null
        }
    }

    val obligatoryCount = entries.count { it.isObligatory }
    val doneObligatory = entries.count { it.isObligatory && it.id in completedToday }
    val goldColor = MaterialTheme.colorScheme.secondary
    val primaryColor = MaterialTheme.colorScheme.primary

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Luxury Emerald Gradient Hero Next Prayer Poster with Geometric Watermark & Gold Frame
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.Transparent,
                border = BorderStroke(1.2.dp, goldColor.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF1A664C), Color(0xFF0C3426))
                        ),
                        RoundedCornerShape(18.dp)
                    )
                    .drawBehind {
                        drawIslamicMandalaRosette(
                            center = Offset(size.width * 0.14f, size.height * 0.28f),
                            outerRadius = size.minDimension * 0.62f,
                            color = Color.White.copy(alpha = 0.06f),
                            strokePx = 1.dp.toPx()
                        )
                    }
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = hijriDate,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = goldColor
                        )
                        Surface(
                            shape = CircleShape,
                            color = goldColor
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isLiveOnline) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (isLiveOnline) "تحديث حي" else "فلكي محلي",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSecondary
                                )
                            }
                        }
                    }

                    nextPrayerInfo?.let { (entry, minsLeft) ->
                        val hrs = minsLeft / 60
                        val mins = minsLeft % 60
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                Text(
                                    text = "الصلاة القادمة • $locationName",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                                Text(
                                    text = entry.nameArabic,
                                    fontFamily = AmiriFontFamily,
                                    fontSize = 38.sp,
                                    lineHeight = 44.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF072219).copy(alpha = 0.62f),
                                border = BorderStroke(1.dp, goldColor.copy(alpha = 0.35f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.End
                                ) {
                                    Text(
                                        text = entry.formatted12h.toArabicDigits(),
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                    Text(
                                        text = if (hrs > 0) {
                                            "متبقي ${hrs.toArabicDigits()} س ${mins.toArabicDigits()} د"
                                        } else {
                                            "بعد ${mins.toArabicDigits()} دقيقة"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = goldColor
                                    )
                                }
                            }
                        }
                    }

                    // 5-segment prayer completion progress bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        entries.filter { it.isObligatory }.forEach { p ->
                            val pDone = p.id in completedToday
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(
                                        if (pDone) goldColor else Color.White.copy(alpha = 0.25f)
                                    )
                            )
                        }
                        Text(
                            text = "${doneObligatory.toArabicDigits()}/${obligatoryCount.toArabicDigits()}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                }
            }
        }

        // 3 Pill Action Controls: Wilaya, GPS, Refresh
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = onOpenCityPicker,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1.1f)
                        .height(48.dp)
                        .testTag("prayer_city_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurface)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("الولاية", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                }
                Surface(
                    onClick = onRequestGps,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("prayer_gps_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurface)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("GPS", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                }
                Surface(
                    onClick = onRefreshOnline,
                    enabled = !isRefreshing,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1.1f)
                        .height(48.dp)
                        .testTag("prayer_refresh_online_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurface)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("تحديث", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = method.titleArabic,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onOpenMethodPicker) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp), tint = primaryColor)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("تغيير الحساب", color = primaryColor)
                }
            }
            val infoMsg = syncMessage ?: gpsNote
            if (!infoMsg.isNullOrBlank()) {
                Text(
                    text = infoMsg,
                    style = MaterialTheme.typography.bodySmall,
                    color = primaryColor
                )
            }
        }

        items(entries, key = { it.id }) { entry ->
            val isNext = nextPrayerInfo?.first?.id == entry.id
            val isDone = entry.id in completedToday
            Surface(
                onClick = { if (entry.isObligatory) onTogglePrayerDone(entry.id) },
                shape = RoundedCornerShape(14.dp),
                color = when {
                    isNext -> primaryColor.copy(alpha = 0.14f)
                    else -> MaterialTheme.colorScheme.surfaceContainerLowest
                },
                border = BorderStroke(
                    if (isNext) 1.6.dp else 1.dp,
                    if (isNext) primaryColor else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("prayer_row_${entry.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val iconVec = when (entry.id) {
                            "sunrise" -> Icons.Rounded.WbTwilight
                            "dhuhr" -> Icons.Rounded.WbSunny
                            "maghrib" -> Icons.Rounded.WbTwilight
                            "isha" -> Icons.Rounded.Bedtime
                            else -> if (isDone) Icons.Rounded.CheckCircle else Icons.Outlined.CheckCircle
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    when {
                                        isDone -> primaryColor
                                        isNext -> primaryColor.copy(alpha = 0.2f)
                                        !entry.isObligatory || entry.id == "maghrib" -> goldColor.copy(alpha = 0.16f)
                                        else -> MaterialTheme.colorScheme.surfaceContainer
                                    }
                                )
                                .border(
                                    1.dp,
                                    when {
                                        isNext -> primaryColor.copy(alpha = 0.55f)
                                        else -> MaterialTheme.colorScheme.outlineVariant
                                    },
                                    RoundedCornerShape(10.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = iconVec,
                                contentDescription = if (isDone) "تمت الصلاة" else null,
                                tint = when {
                                    isDone -> MaterialTheme.colorScheme.onPrimary
                                    isNext -> primaryColor
                                    !entry.isObligatory || entry.id == "maghrib" -> goldColor
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = entry.nameArabic,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (entry.isObligatory) {
                                Text(
                                    text = if (isDone) "مؤدّاة ✓" else if (isNext) "الصلاة القادمة" else "اضغط للتسجيل",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isDone || isNext) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isNext) primaryColor.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            1.dp,
                            if (isNext) primaryColor.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Text(
                            text = entry.formatted12h.toArabicDigits(),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (isNext) primaryColor else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RemindersTab(
    progress: UserProgressData,
    cityName: String,
    onTogglePrayerNotif: (Boolean) -> Unit,
    onUpdateMorningAzkar: (Boolean, Int?, Int?) -> Unit,
    onUpdateEveningAzkar: (Boolean, Int?, Int?) -> Unit,
    onUpdateWirdReminder: (Boolean, Int?, Int?) -> Unit,
    onSendTestNotification: () -> Unit
) {
    val context = LocalContext.current
    var notifNote by remember { mutableStateOf<String?>(null) }

    val hasNotifPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            notifNote = "تم تفعيل إذن الإشعارات بنجاح ✓"
            onSendTestNotification()
        } else {
            notifNote = "يرجى السماح بإذن الإشعارات لتصلك تنبيهات الصلاة والأذكار والورد"
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!hasNotifPermission) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.50f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "اسمح بالإشعارات لتصلك التنبيهات في وقتها",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.secondary,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("grant_notification_permission_button")
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("تفعيل الآن الإشعارات", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }
        }

        item {
            ReminderCard(
                icon = Icons.Rounded.Mosque,
                title = "إنذارات مواقيت الصلاة الخمس",
                subtitle = "إشعار عند دخول كل صلاة حسب توقيت $cityName",
                checked = progress.prayerNotificationsEnabled,
                onCheckedChange = onTogglePrayerNotif
            )
        }

        item {
            ReminderCard(
                icon = Icons.Rounded.WbSunny,
                title = "تذكير أذكار الصباح",
                subtitle = "تنبيه يومي لتلاوة أذكار الصباح وتحصين يومك",
                checked = progress.morningAzkarEnabled,
                hour = progress.morningAzkarHour,
                minute = progress.morningAzkarMinute,
                onCheckedChange = { onUpdateMorningAzkar(it, null, null) },
                onHourDelta = { delta ->
                    onUpdateMorningAzkar(
                        progress.morningAzkarEnabled,
                        (progress.morningAzkarHour + delta + 24) % 24,
                        progress.morningAzkarMinute
                    )
                }
            )
        }

        item {
            ReminderCard(
                icon = Icons.Rounded.Bedtime,
                title = "تذكير أذكار المساء",
                subtitle = "تنبيه يومي لتلاوة أذكار المساء قبل الليل",
                checked = progress.eveningAzkarEnabled,
                hour = progress.eveningAzkarHour,
                minute = progress.eveningAzkarMinute,
                onCheckedChange = { onUpdateEveningAzkar(it, null, null) },
                onHourDelta = { delta ->
                    onUpdateEveningAzkar(
                        progress.eveningAzkarEnabled,
                        (progress.eveningAzkarHour + delta + 24) % 24,
                        progress.eveningAzkarMinute
                    )
                }
            )
        }

        item {
            ReminderCard(
                icon = Icons.Rounded.MenuBook,
                title = "إنذار ذكي للورد والحفظ اليومي",
                subtitle = "يرسل تنبيهاً فقط إذا لم تُكمل هدفك اليومي (${progress.dailyGoal.toArabicDigits()} آية)",
                checked = progress.wirdReminderEnabled,
                hour = progress.wirdReminderHour,
                minute = progress.wirdReminderMinute,
                onCheckedChange = { onUpdateWirdReminder(it, null, null) },
                onHourDelta = { delta ->
                    onUpdateWirdReminder(
                        progress.wirdReminderEnabled,
                        (progress.wirdReminderHour + delta + 24) % 24,
                        progress.wirdReminderMinute
                    )
                }
            )
        }

        item {
            OutlinedButton(
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onSendTestNotification()
                        notifNote = "تم إرسال إشعار تجريبي الآن ✓"
                    }
                },
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("test_notification_button")
            ) {
                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text("اختبار إشعار الآن")
            }
            if (!notifNote.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = notifNote!!,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun ReminderCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    hour: Int? = null,
    minute: Int? = null,
    onCheckedChange: (Boolean) -> Unit,
    onHourDelta: ((Int) -> Unit)? = null
) {
    val goldColor = MaterialTheme.colorScheme.secondary
    val primaryColor = MaterialTheme.colorScheme.primary

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            1.dp,
            if (checked) primaryColor.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = goldColor,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Switch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = primaryColor
                    )
                )
            }

            if (checked && hour != null && minute != null && onHourDelta != null) {
                val period = if (hour < 12) "ص" else "م"
                val displayHour = when {
                    hour == 0 -> 12
                    hour > 12 -> hour - 12
                    else -> hour
                }
                val formatted = "%02d:%02d $period".format(displayHour, minute).toArabicDigits()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = primaryColor.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "وقت التنبيه: $formatted",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = primaryColor,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            onClick = { onHourDelta(-1) },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Remove, contentDescription = "إنقاص ساعة", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
                            }
                        }
                        Surface(
                            onClick = { onHourDelta(1) },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Add, contentDescription = "زيادة ساعة", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TasbihTab(
    progress: UserProgressData,
    onIncrement: () -> Unit,
    onResetCycle: () -> Unit,
    onSelectPreset: (String) -> Unit,
    onSelectTarget: (Int) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val activePreset = remember(progress.tasbihDhikrId) {
        TasbihCatalog.findById(progress.tasbihDhikrId)
    }
    val targets = remember { listOf(33, 99, 100, 0) }
    val primary = MaterialTheme.colorScheme.primary
    val gold = MaterialTheme.colorScheme.secondary

    val sweepFraction = if (progress.tasbihTarget > 0) {
        (progress.tasbihCycleCount.toFloat() / progress.tasbihTarget.toFloat()).coerceIn(0f, 1f)
    } else {
        ((progress.tasbihCycleCount % 100) / 100f)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(TasbihCatalog.presets, key = { it.id }) { preset ->
                val selected = preset.id == activePreset.id
                Surface(
                    onClick = { onSelectPreset(preset.id) },
                    shape = CircleShape,
                    color = if (selected) primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(
                        if (selected) 1.5.dp else 1.dp,
                        if (selected) primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.height(48.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = preset.arabicText,
                            fontFamily = AmiriFontFamily,
                            fontSize = 16.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("الهدف:", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            targets.forEach { t ->
                val selected = progress.tasbihTarget == t
                Surface(
                    onClick = { onSelectTarget(t) },
                    shape = CircleShape,
                    color = if (selected) gold.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(
                        if (selected) 1.4.dp else 1.dp,
                        if (selected) gold else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.height(48.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (t == 0) "مفتوح" else t.toArabicDigits(),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) gold else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Dhikr Display Box
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = activePreset.arabicText,
                    fontFamily = AmiriFontFamily,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = primary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = activePreset.virtue,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Ornamental Geometric Lattice Ring + Mint Circular Tap Button
        Box(
            modifier = Modifier.size(256.dp),
            contentAlignment = Alignment.Center
        ) {
            TasbihLatticeRing(
                sweepFraction = sweepFraction,
                goldColor = gold,
                emeraldColor = primary,
                trackColor = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.fillMaxSize()
            )
            Surface(
                onClick = {
                    val reachedTarget = progress.tasbihTarget > 0 &&
                        progress.tasbihCycleCount + 1 == progress.tasbihTarget
                    haptic.performHapticFeedback(
                        if (reachedTarget) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
                    )
                    onIncrement()
                },
                shape = CircleShape,
                color = Color.Transparent,
                modifier = Modifier
                    .size(172.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(primary, primary.copy(alpha = 0.78f))
                        ),
                        CircleShape
                    )
                    .testTag("tasbih_tap_button")
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (progress.tasbihTarget > 0) {
                            "${progress.tasbihCycleCount.toArabicDigits()} من ${progress.tasbihTarget.toArabicDigits()}"
                        } else {
                            progress.tasbihCycleCount.toArabicDigits()
                        },
                        fontSize = if (progress.tasbihTarget > 0) 26.sp else 44.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.TouchApp,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.90f),
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "اضغط للتسبيح",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = gold.copy(alpha = 0.12f),
                border = BorderStroke(1.2.dp, gold.copy(alpha = 0.6f))
            ) {
                Text(
                    text = "إجمالي التسبيحات: ${progress.tasbihTotal.toArabicDigits()}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = gold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
            Surface(
                onClick = onResetCycle,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, primary.copy(alpha = 0.45f)),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("tasbih_reset_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp), tint = primary)
                    Text("تصفير الدورة", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = primary)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CityPickerSheet(
    selectedCityId: String,
    onCitySelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showAlgeriaOnly by remember { mutableStateOf(true) }
    var search by remember { mutableStateOf("") }

    val baseList = if (showAlgeriaOnly) PrayerCitiesCatalog.algerianWilayas else PrayerCitiesCatalog.worldCities
    val filtered = remember(baseList, search) {
        if (search.isBlank()) baseList
        else baseList.filter {
            it.nameArabic.contains(search) || it.countryArabic.contains(search)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("ولايات الجزائر ومدن العالم", style = MaterialTheme.typography.headlineSmall)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = showAlgeriaOnly,
                    onClick = { showAlgeriaOnly = true },
                    label = { Text("ولايات الجزائر (٥٨)") }
                )
                FilterChip(
                    selected = !showAlgeriaOnly,
                    onClick = { showAlgeriaOnly = false },
                    label = { Text("مدن العالم") }
                )
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("ابحث بالاسم أو رقم الولاية...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            LazyColumn(
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.id }) { city ->
                    val selected = city.id == selectedCityId
                    Surface(
                        onClick = { onCitySelected(city.id) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(city.nameArabic, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    city.countryArabic,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = "محددة", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MethodPickerSheet(
    selectedMethodId: String,
    onMethodSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("طريقة حساب المواقيت", style = MaterialTheme.typography.headlineSmall)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق")
                }
            }
            PrayerCalcMethod.entries.forEach { method ->
                val selected = method.id == selectedMethodId
                Surface(
                    onClick = { onMethodSelected(method.id) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(method.titleArabic, style = MaterialTheme.typography.titleMedium)
                        if (selected) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@SuppressLint("MissingPermission")
private fun readLastKnownCoordinates(context: Context): Pair<Double, Double>? {
    val manager = context.getSystemService(LocationManager::class.java) ?: return null
    val providers = listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
        LocationManager.PASSIVE_PROVIDER
    )
    val best = providers.mapNotNull { provider ->
        runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
    }.minByOrNull { abs(it.accuracy) }
    return best?.let { it.latitude to it.longitude }
}
