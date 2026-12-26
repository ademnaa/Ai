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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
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
import androidx.compose.ui.graphics.Brush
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "العبادة والتنبيهات",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    WorshipSection.entries.forEach { section ->
                        val selected = activeSection == section
                        val bg by animateColorAsState(
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                            label = "worship_seg_bg"
                        )
                        val fg by animateColorAsState(
                            if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            label = "worship_seg_fg"
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(CircleShape)
                                .background(bg)
                                .clickable { activeSection = section }
                                .testTag("worship_tab_${section.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = section.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = fg,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onRequestGps,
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

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Next Prayer Hero Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
                                )
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = hijriDate,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.92f)
                            )
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isLiveOnline) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (isLiveOnline) "دقيق (نت)" else "فلكي (محلي)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary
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
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                    )
                                    Text(
                                        text = entry.nameArabic,
                                        fontFamily = AmiriFontFamily,
                                        fontSize = 34.sp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = entry.formatted12h.toArabicDigits(),
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Text(
                                        text = if (hrs > 0) {
                                            "متبقي ${hrs.toArabicDigits()} س و ${mins.toArabicDigits()} د"
                                        } else {
                                            "متبقي ${mins.toArabicDigits()} دقيقة"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                                    )
                                }
                            }
                        }

                        Text(
                            text = "صلوات اليوم المنجزة: ${doneObligatory.toArabicDigits()} / ${obligatoryCount.toArabicDigits()}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.86f)
                        )
                    }
                }
            }
        }

        // Action strip: Algeria 58 Wilaya picker, GPS, Method, Refresh Online
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenCityPicker,
                    modifier = Modifier
                        .weight(1.1f)
                        .height(48.dp)
                        .testTag("prayer_city_button")
                ) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("الولاية", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onRequestGps,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("prayer_gps_button")
                ) {
                    Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("GPS", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onRefreshOnline,
                    enabled = !isRefreshing,
                    modifier = Modifier
                        .weight(1.1f)
                        .height(48.dp)
                        .testTag("prayer_refresh_online_button")
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("تحديث", maxLines = 1)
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
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onOpenMethodPicker) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("تغيير الحساب")
                }
            }
            val infoMsg = syncMessage ?: gpsNote
            if (!infoMsg.isNullOrBlank()) {
                Text(
                    text = infoMsg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        items(entries, key = { it.id }) { entry ->
            val isNext = nextPrayerInfo?.first?.id == entry.id
            val isDone = entry.id in completedToday
            Surface(
                onClick = { if (entry.isObligatory) onTogglePrayerDone(entry.id) },
                shape = RoundedCornerShape(18.dp),
                color = when {
                    isNext -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    isDone -> MaterialTheme.colorScheme.surfaceContainer
                    else -> MaterialTheme.colorScheme.surfaceContainerLow
                },
                border = BorderStroke(
                    if (isNext) 1.5.dp else 1.dp,
                    if (isNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("prayer_row_${entry.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (entry.isObligatory) {
                            Icon(
                                imageVector = if (isDone) Icons.Rounded.CheckCircle else Icons.Outlined.CheckCircle,
                                contentDescription = if (isDone) "تمت الصلاة" else "تحديد كمؤداة",
                                tint = if (isDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(26.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AccessTime,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(24.dp)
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
                                    text = if (isDone) "تقبّل الله طاعتك" else "اضغط لتسجيل الأداء",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Text(
                        text = entry.formatted12h.toArabicDigits(),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (isNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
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
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "اسمح بالإشعارات لتصلك التنبيهات في وقتها",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Button(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("grant_notification_permission_button")
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("تفعيل إذن الإشعارات")
                        }
                    }
                }
            }
        }

        item {
            ReminderCard(
                title = "إنذارات مواقيت الصلاة الخمس",
                subtitle = "إشعار عند دخول كل صلاة حسب توقيت $cityName",
                checked = progress.prayerNotificationsEnabled,
                onCheckedChange = onTogglePrayerNotif
            )
        }

        item {
            ReminderCard(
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
    title: String,
    subtitle: String,
    checked: Boolean,
    hour: Int? = null,
    minute: Int? = null,
    onCheckedChange: (Boolean) -> Unit,
    onHourDelta: ((Int) -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            if (checked) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = checked, onCheckedChange = onCheckedChange)
            }

            if (checked && hour != null && minute != null && onHourDelta != null) {
                val formatted = "%02d:%02d".format(hour, minute).toArabicDigits()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "وقت التنبيه: $formatted",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onHourDelta(-1) }) {
                            Icon(Icons.Rounded.Remove, contentDescription = "إنقاص ساعة")
                        }
                        IconButton(onClick = { onHourDelta(1) }) {
                            Icon(Icons.Rounded.Add, contentDescription = "زيادة ساعة")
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        androidx.compose.foundation.lazy.LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(TasbihCatalog.presets, key = { it.id }) { preset ->
                FilterChip(
                    selected = preset.id == activePreset.id,
                    onClick = { onSelectPreset(preset.id) },
                    label = { Text(preset.arabicText, fontFamily = AmiriFontFamily, fontSize = 15.sp) }
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("الهدف:", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            targets.forEach { t ->
                FilterChip(
                    selected = progress.tasbihTarget == t,
                    onClick = { onSelectTarget(t) },
                    label = { Text(if (t == 0) "مفتوح" else t.toArabicDigits()) }
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = activePreset.arabicText,
                    fontFamily = AmiriFontFamily,
                    fontSize = 28.sp,
                    color = MaterialTheme.colorScheme.primary,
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
            color = MaterialTheme.colorScheme.primary,
            shadowElevation = 8.dp,
            border = BorderStroke(4.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)),
            modifier = Modifier
                .size(210.dp)
                .testTag("tasbih_tap_button")
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = progress.tasbihCycleCount.toArabicDigits(),
                    fontSize = 54.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                if (progress.tasbihTarget > 0) {
                    Text(
                        text = "من ${progress.tasbihTarget.toArabicDigits()}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TouchApp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "اضغط للتسبيح",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = "إجمالي التسبيحات: ${progress.tasbihTotal.toArabicDigits()}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
            TextButton(
                onClick = onResetCycle,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("tasbih_reset_button")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(4.dp))
                Text("تصفير الدورة")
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
