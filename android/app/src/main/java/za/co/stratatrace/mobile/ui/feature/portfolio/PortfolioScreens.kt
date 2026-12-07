package za.co.stratatrace.mobile.ui.feature.portfolio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.runtime.DisposableEffect
import org.osmdroid.config.Configuration as OsmConfiguration
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker as OsmMarker

import za.co.stratatrace.mobile.domain.model.*
import za.co.stratatrace.mobile.domain.validation.InspectionValidator
import za.co.stratatrace.mobile.ui.components.*
import za.co.stratatrace.mobile.ui.theme.*
import androidx.compose.ui.res.stringResource
import za.co.stratatrace.mobile.R
import za.co.stratatrace.mobile.BuildConfig
import java.util.Locale

@Composable
fun PortfolioScreen(
    summary: PortfolioSummary,
    onCase: (String) -> Unit,
    onStructures: () -> Unit,
    onNotifications: () -> Unit,
    onSettings: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(Carbon).verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 20.dp)) {
        ScreenTitle(stringResource(R.string.nav_portfolio), stringResource(R.string.portfolio_subtitle),
            trailing = {
                TextButton(onClick = onNotifications) {
                    Text(stringResource(R.string.activity_label), color = SignalOrange,
                        style = MaterialTheme.typography.labelMedium)
                }
            })
        Spacer(Modifier.height(26.dp))
        SectionLabel("Today's overview")
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            MetricCard(summary.assignedCount.toString(), stringResource(R.string.assigned), Modifier.weight(1f), WarmIvory)
            MetricCard(summary.highRiskCount.toString(), stringResource(R.string.high_risk), Modifier.weight(1f), SignalOrange)
            MetricCard(summary.syncPendingCount.toString(), stringResource(R.string.sync_pending), Modifier.weight(1f), SteelBlue)
        }
        Spacer(Modifier.height(29.dp))
        SectionLabel(stringResource(R.string.urgent_cases))
        Spacer(Modifier.height(12.dp))
        if (summary.urgentCases.isEmpty()) {
            StCard {
                Text(stringResource(R.string.no_urgent_cases), color = WarmIvory, style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.no_urgent_detail),
                    color = SecondaryText, style = MaterialTheme.typography.bodySmall)
            }
        } else {
            summary.urgentCases.take(4).forEach { case ->
                StCard(modifier = Modifier.padding(bottom = 10.dp),
                    borderColor = if (case.riskTier.equals("HIGH", true)) HighRed else BorderCarbon,
                    onClick = { onCase(case.caseId) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${case.caseCode} • ${case.structureName}",
                                color = WarmIvory, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            Text(case.title, color = SecondaryText,
                                style = MaterialTheme.typography.bodySmall)
                        }
                        StatusPill(localizedRisk(case.riskTier),
                            color = if (case.riskTier.equals("HIGH", true)) HighRed else WatchAmber)
                    }
                }
            }
        }
        Spacer(Modifier.height(25.dp))
        SectionLabel(stringResource(R.string.your_workspace))
        Spacer(Modifier.height(12.dp))
        StCard(onClick = onStructures) {
            Text(stringResource(R.string.browse_structures_arrow), color = WarmIvory,
                style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.search_assets_map), color = SecondaryText,
                style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton(stringResource(R.string.activity_label), onNotifications, Modifier.weight(1f), BorderCarbon)
            SecondaryButton(stringResource(R.string.nav_settings), onSettings, Modifier.weight(1f), BorderCarbon)
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
fun StructuresScreen(
    structures: List<StructureSummary>,
    onStructure: (String) -> Unit,
    onQr: () -> Unit,
    onFilters: () -> Unit,
    onMap: () -> Unit,
    onAddStructure: () -> Unit,
    riskFilter: String = "All",
    caseFilter: String = "All",
    onClearFilters: () -> Unit = {}
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Carbon)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        var search by rememberSaveable { mutableStateOf("") }
        var selectedType by rememberSaveable { mutableStateOf("All") }

        ScreenTitle(stringResource(R.string.structures_title), stringResource(R.string.structures_subtitle))
        Spacer(Modifier.height(22.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StField(
                stringResource(R.string.search_structures),
                search,
                modifier = Modifier.weight(1f),
                onValueChange = { search = it }
            )
            Button(
                onClick = onQr,
                modifier = Modifier.size(58.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SignalOrange)
            ) { Icon(Icons.Outlined.QrCodeScanner, null) }
        }

        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PrimaryButton(stringResource(R.string.add_structure_plus), onAddStructure, Modifier.weight(1f))
            SecondaryButton(stringResource(R.string.filters), onFilters, Modifier.weight(1f), BorderCarbon)
        }
        if (riskFilter != "All" || caseFilter != "All") {
            Spacer(Modifier.height(8.dp))
            Text("Active filters: Risk $riskFilter · Cases $caseFilter", color = WatchAmber,
                style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf("All", "Bridges", "Buildings", "Walls", "Tanks").forEach { option ->
                FilterChip(selected = selectedType == option,
                    onClick = { selectedType = option }, label = { Text(localizedStructureCategory(option)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SurfaceCarbonAlt,
                        selectedLabelColor = SignalOrange,
                        labelColor = SecondaryText))
            }
        }

        Spacer(Modifier.height(18.dp))
        StCard(onClick = onMap, borderColor = SteelBlue) {
            Text(stringResource(R.string.explore_locations), color = WarmIvory,
                style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.view_real_pins),
                color = SecondaryText, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.open_map_arrow), modifier = Modifier.fillMaxWidth(),
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                color = SignalOrange, style = MaterialTheme.typography.labelLarge)
        }

        Spacer(Modifier.height(22.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            SectionLabel(stringResource(R.string.nav_structures))
            TextButton(onClick = { selectedType = "All"; search = ""; onClearFilters() }) {
                Text(stringResource(R.string.clear_filters), color = SignalOrange)
            }
        }

        val filteredStructures = structures.filter { structure ->
            val matchesSearch = search.isBlank() ||
                structure.name.contains(search, ignoreCase = true) ||
                structure.assetCode.contains(search, ignoreCase = true)
            val matchesType = when (selectedType) {
                "Bridges" -> structure.type.contains("Bridge", ignoreCase = true) ||
                    structure.type.contains("Pedestrian", ignoreCase = true)
                "Buildings" -> structure.type.contains("Building", ignoreCase = true)
                "Walls" -> structure.type.contains("Wall", ignoreCase = true)
                "Tanks" -> structure.type.contains("Tank", ignoreCase = true)
                else -> true
            }
            val matchesRisk = riskFilter == "All" || structure.riskTier.equals(riskFilter, ignoreCase = true)
            val matchesCase = caseFilter == "All" ||
                (caseFilter == "Open" && structure.openCases > 0) ||
                (caseFilter == "No open cases" && structure.openCases == 0)
            matchesSearch && matchesType && matchesRisk && matchesCase
        }

        if (filteredStructures.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.ui_empty_structures_title),
                message = if (search.isNotBlank() || selectedType != "All" ||
                    riskFilter != "All" || caseFilter != "All")
                    "No structures match the selected search or filters. Clear filters to see all assets."
                    else "No structures have been registered in this workspace yet.",
                actionLabel = if (search.isNotBlank() || selectedType != "All" ||
                    riskFilter != "All" || caseFilter != "All") "Clear search and filters" else null,
                onAction = if (search.isNotBlank() || selectedType != "All" ||
                    riskFilter != "All" || caseFilter != "All")
                    ({ search = ""; selectedType = "All"; onClearFilters() }) else null
            )
        } else {
            filteredStructures.forEach { structure ->
                StCard(
                    modifier = Modifier.padding(bottom = 10.dp),
                    onClick = { onStructure(structure.structureId) },
                    borderColor = if (structure.riskTier == "HIGH") SignalOrange else BorderCarbon
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "${structure.name} • ${structure.assetCode}",
                            style = MaterialTheme.typography.titleMedium,
                            color = WarmIvory
                        )
                        Text(
                            localizedRisk(structure.riskTier),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (structure.riskTier == "HIGH") SignalOrange else NormalGreen
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.open_cases_format, structure.openCases), style = MaterialTheme.typography.bodySmall, color = SecondaryText)
                }
            }
        }
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
fun StructureDetailScreen(
    detail: StructureDetail?,
    onNewCase: () -> Unit,
    onGenerateReport: () -> Unit,
    onCase: (String) -> Unit
) {
    if (detail == null) {
        Column(
            Modifier.fillMaxSize().background(Carbon).padding(18.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ScreenTitle(stringResource(R.string.structure_unavailable), "The selected structure has not loaded yet.")
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.structure_unavailable_desc), color = SecondaryText)
        }
        return
    }
    val current = detail

    Column(
        Modifier.fillMaxSize().background(Carbon).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 18.dp)
    ) {
        ScreenTitle(current.name, "Asset ${current.assetCode}")
        Spacer(Modifier.height(18.dp))
        StCard {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column { Text(current.type, color = WarmIvory); Text(stringResource(R.string.type_label), color = SecondaryText, style = MaterialTheme.typography.bodySmall) }
                Column { Text(current.lastInspection, color = WarmIvory); Text(stringResource(R.string.last_inspection), color = SecondaryText, style = MaterialTheme.typography.bodySmall) }
                Column { Text(current.openCases.toString(), color = WarmIvory); Text(stringResource(R.string.open_cases), color = SecondaryText, style = MaterialTheme.typography.bodySmall) }
            }
        }

        Spacer(Modifier.height(24.dp)); SectionLabel(stringResource(R.string.elements)); Spacer(Modifier.height(10.dp))
        current.elements.forEach { element ->
            StCard(
                modifier = Modifier.padding(bottom = 10.dp),
                borderColor = if (element.highlighted) SignalOrange else BorderCarbon
            ) {
                Text(element.label, style = MaterialTheme.typography.titleMedium, color = WarmIvory)
                Text("${element.type} • ${element.subtitle}", style = MaterialTheme.typography.bodySmall, color = SecondaryText)
            }
        }

        Spacer(Modifier.height(12.dp)); SectionLabel(stringResource(R.string.active_monitoring_cases)); Spacer(Modifier.height(10.dp))
        current.cases.forEach { case ->
            StCard(
                modifier = Modifier.padding(bottom = 10.dp),
                borderColor = if (case.riskTier == "HIGH") SignalOrange else BorderCarbon,
                onClick = { onCase(case.caseId) }
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${case.caseCode} • ${case.title}", style = MaterialTheme.typography.titleMedium, color = WarmIvory)
                    Text(localizedRisk(case.riskTier), color = if (case.riskTier == "HIGH") SignalOrange else SecondaryText, style = MaterialTheme.typography.labelMedium)
                }
                Text(case.subtitle, style = MaterialTheme.typography.bodySmall, color = SecondaryText)
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryButton(stringResource(R.string.new_case), onNewCase, Modifier.weight(1f))
            SecondaryButton(stringResource(R.string.generate_report), onGenerateReport, Modifier.weight(1f), BorderCarbon)
        }
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
fun AddStructureScreen(onCreate: (String, String, String, Double, Double, String) -> Unit) {
    var name by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var code by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var type by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("RoadBridge") }
    var location by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var typeMenuExpanded by remember { mutableStateOf(false) }

    var nameError by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var codeError by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var typeError by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var coordinateError by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var locationError by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }

    val structureNameRequired = stringResource(R.string.validation_structure_name_required)
    val assetCodeRequired = stringResource(R.string.validation_asset_code_required)
    val assetCodeFormat = stringResource(R.string.validation_asset_code_format)
    val structureTypeRequired = stringResource(R.string.validation_structure_type_required)
    val locationRequired = stringResource(R.string.validation_location_required)
    val requestDeviceLocation = rememberDeviceLocationAction(
        onLocation = { latitude, longitude ->
            location = String.format(Locale.US, "%.6f, %.6f", latitude, longitude)
            locationError = null
        },
        onError = { locationError = it }
    )

    Column(Modifier.fillMaxSize().background(Carbon).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 18.dp)) {
        ScreenTitle(stringResource(R.string.add_structure_title), stringResource(R.string.add_structure_subtitle))
        Spacer(Modifier.height(20.dp))
        StField(
            stringResource(R.string.structure_name),
            name,
            error = nameError,
            onValueChange = {
                name = it
                nameError = null
            }
        )
        Spacer(Modifier.height(10.dp))
        StField(
            stringResource(R.string.asset_code),
            code,
            error = codeError,
            onValueChange = { code = it; codeError = null }
        )
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.structure_type), color = SecondaryText,
            style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(5.dp))
        Box(Modifier.fillMaxWidth()) {
            val displayType = when (type) {
                "RoadBridge" -> "Road bridge"
                "PedestrianStructure" -> "Pedestrian structure"
                else -> type
            }
            SecondaryButton("$displayType   ▾", { typeMenuExpanded = true },
                Modifier.fillMaxWidth(), BorderCarbon)
            DropdownMenu(expanded = typeMenuExpanded, onDismissRequest = { typeMenuExpanded = false }) {
                listOf("RoadBridge", "PedestrianStructure", "Building", "Wall", "Tank", "Other").forEach { option ->
                    DropdownMenuItem(text = { Text(option) }, onClick = {
                        type = option; typeError = null; typeMenuExpanded = false
                    })
                }
            }
        }
        typeError?.let { Text(it, color = HighRed, style = MaterialTheme.typography.bodySmall) }
        Spacer(Modifier.height(10.dp))
        StField(
            "GPS coordinates (latitude, longitude)",
            location,
            error = locationError,
            onValueChange = {
                location = it
                locationError = null
            }
        )
        Spacer(Modifier.height(8.dp))
        SecondaryButton(
            "Use my current location",
            requestDeviceLocation,
            Modifier.fillMaxWidth(), BorderCarbon
        )
        Text(stringResource(R.string.gps_explanation),
            color = SecondaryText, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(16.dp))
        StCard(borderColor = FieldOlive) {
            SectionLabel(stringResource(R.string.asset_context))
            Text(stringResource(R.string.asset_context_body), color = SecondaryText, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(28.dp))
        PrimaryButton(
            stringResource(R.string.create_structure),
            onClick = {
                nameError =
                    if (InspectionValidator.validateRequired(name, "Structure name") != null) {
                        structureNameRequired
                    } else {
                        null
                    }

                codeError =
                    when {
                        code.isBlank() -> assetCodeRequired
                        InspectionValidator.validateAssetCode(code) != null -> assetCodeFormat
                        else -> null
                    }

                typeError =
                    if (InspectionValidator.validateRequired(type, "Structure type") != null) {
                        structureTypeRequired
                    } else {
                        null
                    }

                locationError =
                    if (InspectionValidator.validateRequired(location, "Location") != null) {
                        locationRequired
                    } else {
                        null
                    }

                val parts = location.split(",").map { it.trim().toDoubleOrNull() }
                val lat = parts.getOrNull(0)
                val lon = parts.getOrNull(1)
                coordinateError = if (parts.size != 2 || lat == null || lon == null || lat !in -90.0..90.0 || lon !in -180.0..180.0)
                    "Enter valid GPS coordinates, for example -26.2041, 28.0473" else null
                locationError = coordinateError
                if (
                    nameError == null &&
                    codeError == null &&
                    typeError == null &&
                    locationError == null
                ) {
                    onCreate(name.trim(), code.trim(), type.trim(), lat!!, lon!!, "")
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun SearchFiltersScreen(
    initialRisk: String,
    initialCaseState: String,
    onApply: (String, String) -> Unit
) {
    var risk by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initialRisk) }
    var caseState by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initialCaseState) }
    Column(Modifier.fillMaxSize().background(Carbon)
        .verticalScroll(rememberScrollState()).padding(18.dp)) {
        ScreenTitle(stringResource(R.string.filter_structures), stringResource(R.string.filter_desc))
        Spacer(Modifier.height(24.dp))
        SectionLabel(stringResource(R.string.risk_level))
        Spacer(Modifier.height(10.dp))
        listOf("All", "HIGH", "LOW").forEach { option ->
            FilterOptionCard(if (option == "All") stringResource(R.string.all) else localizedRisk(option), risk == option) { risk = option }
            Spacer(Modifier.height(8.dp))
        }
        Spacer(Modifier.height(22.dp))
        SectionLabel(stringResource(R.string.monitoring_cases_label))
        Spacer(Modifier.height(10.dp))
        listOf("All", "Open", "No open cases").forEach { option ->
            FilterOptionCard(when (option) { stringResource(R.string.all) -> stringResource(R.string.all); stringResource(R.string.open_label) -> stringResource(R.string.open_label); stringResource(R.string.no_open_cases) -> stringResource(R.string.no_open_cases); else -> option }, caseState == option) { caseState = option }
            Spacer(Modifier.height(8.dp))
        }
        Spacer(Modifier.height(20.dp))
        PrimaryButton("Show matching structures", { onApply(risk, caseState) }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        SecondaryButton(stringResource(R.string.clear_all_filters), { risk = "All"; caseState = "All" }, Modifier.fillMaxWidth(), BorderCarbon)
    }
}

@Composable
private fun FilterOptionCard(title: String, selected: Boolean, onClick: () -> Unit) {
    StCard(onClick = onClick, borderColor = if (selected) SignalOrange else BorderCarbon,
        containerColor = if (selected) SurfaceCarbonAlt else SurfaceCarbon) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = selected, onClick = onClick,
                colors = RadioButtonDefaults.colors(selectedColor = SignalOrange))
            Spacer(Modifier.width(6.dp))
            Text(title, style = MaterialTheme.typography.bodyLarge, color = WarmIvory)
        }
    }
}

/**
 * Field map and location-aware weather.
 * OSM maps require no Google Maps key. The public OSM tile service is intended
 * for modest interactive use; large-scale deployments must use their own provider.
 */
@Composable
fun StructureMapScreen(
    structures: List<StructureSummary>,
    weather: CurrentWeather?,
    weatherLoading: Boolean,
    weatherError: String?,
    onRefreshWeather: () -> Unit,
    onSelectStructure: (StructureSummary) -> Unit,
    onStructure: (String) -> Unit,
    onCurrentLocationWeather: (Double, Double) -> Unit
) {
    val validStructures = remember(structures) {
        structures.filter {
            it.latitude in -90.0..90.0 && it.longitude in -180.0..180.0 &&
                !(it.latitude == 0.0 && it.longitude == 0.0)
        }
    }
    var selectedStructureId by remember { mutableStateOf<String?>(null) }
    var currentLocation by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var locationError by remember { mutableStateOf<String?>(null) }
    var weatherContext by remember { mutableStateOf("selected structure") }
    val requestLocation = rememberDeviceLocationAction(
        onLocation = { lat, lon ->
            currentLocation = lat to lon
            selectedStructureId = null
            locationError = null
            weatherContext = "your current location"
            onCurrentLocationWeather(lat, lon)
        },
        onError = { locationError = it }
    )
    val selectStructure: (StructureSummary) -> Unit = { structure ->
        selectedStructureId = structure.structureId
        weatherContext = structure.name
        onSelectStructure(structure)
    }
    LaunchedEffect(validStructures.firstOrNull()?.structureId) {
        val first = validStructures.firstOrNull()
        if (first != null && weather == null && currentLocation == null) {
            selectStructure(first)
        }
    }

    Column(
        Modifier.fillMaxSize().background(Carbon).verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 18.dp)
    ) {
        ScreenTitle(stringResource(R.string.structure_map), stringResource(R.string.risk_aware_portfolio))
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton(stringResource(R.string.use_my_location), requestLocation, Modifier.weight(1f), BorderCarbon)
            if (validStructures.isNotEmpty()) {
                SecondaryButton(stringResource(R.string.first_site), {
                    selectStructure(validStructures.first())
                }, Modifier.weight(1f), BorderCarbon)
            }
        }
        if (locationError != null) {
            Spacer(Modifier.height(8.dp))
            Text(locationError.orEmpty(), color = SignalOrange,
                style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(10.dp))
        StCard(modifier = Modifier.height(370.dp)) {
            OpenStreetMapView(
                structures = validStructures,
                selectedStructureId = selectedStructureId,
                currentLocation = currentLocation,
                onSelectStructure = selectStructure,
                modifier = Modifier.fillMaxSize()
            )
        }
        Text("© OpenStreetMap contributors · Interactive map requires internet access",
            color = SecondaryText, style = MaterialTheme.typography.bodySmall)
        if (validStructures.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            SectionLabel("Structures (${validStructures.size})")
            validStructures.take(20).forEach { structure ->
                StCard(modifier = Modifier.padding(vertical = 4.dp),
                    onClick = { selectStructure(structure); onStructure(structure.structureId) }) {
                    Text(structure.name, color = WarmIvory)
                    Text("${structure.assetCode} · ${structure.latitude}, ${structure.longitude}",
                        color = SecondaryText, style = MaterialTheme.typography.bodySmall)
                }
            }
        } else {
            Text("No structures with valid GPS coordinates. Tap 'Use my location' to centre the map.",
                color = SecondaryText, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(12.dp))
        StCard(borderColor = SteelBlue) {
            SectionLabel("Current weather")
            Spacer(Modifier.height(8.dp))
            when {
                weatherLoading -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Loading live conditions…", color = SecondaryText)
                }
                weatherError != null -> {
                    Text(weatherError, color = SignalOrange, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    SecondaryButton("Retry weather", onRefreshWeather, Modifier.fillMaxWidth(), BorderCarbon)
                }
                weather != null -> {
                    Text("Weather for $weatherContext", color = SecondaryText,
                        style = MaterialTheme.typography.bodySmall)
                    Text(String.format(Locale.US, "%.1f°C", weather.temperatureC),
                        color = WarmIvory, style = MaterialTheme.typography.headlineMedium)
                    Text(weatherDescription(weather.weatherCode), color = WarmIvory)
                    Text(String.format(Locale.US, "Feels like %.1f°C · Humidity %d%%",
                        weather.apparentTemperatureC, weather.relativeHumidity),
                        color = SecondaryText, style = MaterialTheme.typography.bodySmall)
                    Text(String.format(Locale.US, "Wind %.1f km/h · Updated %s",
                        weather.windSpeedKmh, weather.observedAt),
                        color = SecondaryText, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    SecondaryButton("Refresh weather", onRefreshWeather, Modifier.fillMaxWidth(), BorderCarbon)
                }
                else -> {
                    Text("Select a structure on the map or use your location to load weather.",
                        color = SecondaryText, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    SecondaryButton("Use my location for weather", requestLocation,
                        Modifier.fillMaxWidth(), BorderCarbon)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text("Forecast data: Open-Meteo (CC BY 4.0). Conditions are approximate; not for safety-critical engineering decisions.",
                color = SecondaryText, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun OpenStreetMapView(
    structures: List<StructureSummary>,
    selectedStructureId: String?,
    currentLocation: Pair<Double, Double>?,
    onSelectStructure: (StructureSummary) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    // OSM requires a real application-specific User-Agent, cached tiles and attribution.
    val mapView = remember(context) {
        OsmConfiguration.getInstance().userAgentValue =
            "StrataTrace/${BuildConfig.VERSION_NAME} (za.co.stratatrace.mobile)"
        MapView(context).apply {
            // Explicit HTTPS tile host required by OSM's current tile-usage policy.
            setTileSource(XYTileSource(
                "OpenStreetMap", 0, 19, 256, ".png",
                arrayOf("https://tile.openstreetmap.org/")
            ))
            setMultiTouchControls(true)
            minZoomLevel = 2.0
            maxZoomLevel = 19.0
            controller.setZoom(if (structures.isEmpty()) 3.0 else 12.0)
            structures.firstOrNull()?.let {
                controller.setCenter(GeoPoint(it.latitude, it.longitude))
            }
        }
    }
    DisposableEffect(mapView) {
        mapView.onResume()
        onDispose { mapView.onPause(); mapView.onDetach() }
    }
    AndroidView(factory = { mapView }, modifier = modifier, update = { map ->
        map.overlays.clear()
        structures.forEach { structure ->
            OsmMarker(map).apply {
                position = GeoPoint(structure.latitude, structure.longitude)
                title = structure.name
                snippet = "${structure.assetCode} · ${structure.openCases} open cases"
                setAnchor(OsmMarker.ANCHOR_CENTER, OsmMarker.ANCHOR_BOTTOM)
                setOnMarkerClickListener { marker, _ ->
                    onSelectStructure(structure)
                    marker.showInfoWindow()
                    true
                }
                map.overlays.add(this)
            }
        }
        currentLocation?.let { (lat, lon) ->
            OsmMarker(map).apply {
                position = GeoPoint(lat, lon)
                title = "My location (approximate)"
                map.overlays.add(this)
            }
        }
        map.invalidate()
    })
    LaunchedEffect(currentLocation) {
        currentLocation?.let { (lat, lon) ->
            mapView.controller.setZoom(15.0)
            mapView.controller.animateTo(GeoPoint(lat, lon))
        }
    }
    LaunchedEffect(selectedStructureId) {
        structures.firstOrNull { it.structureId == selectedStructureId }?.let {
            mapView.controller.animateTo(GeoPoint(it.latitude, it.longitude))
        }
    }
}

private fun weatherDescription(code: Int): String = when (code) {
    0 -> "Clear sky"
    1, 2 -> "Mostly clear / partly cloudy"
    3 -> "Overcast"
    45, 48 -> "Fog"
    51, 53, 55, 56, 57 -> "Drizzle"
    61, 63, 65, 66, 67 -> "Rain"
    71, 73, 75, 77, 85, 86 -> "Snow"
    80, 81, 82 -> "Rain showers"
    95, 96, 99 -> "Thunderstorm"
    else -> "Weather conditions"
}

@Composable
private fun localizedStructureCategory(value: String): String = when (value) {
    "All" -> stringResource(R.string.all)
    "Bridges" -> stringResource(R.string.bridges)
    "Buildings" -> stringResource(R.string.buildings)
    "Walls" -> stringResource(R.string.walls_label)
    "Tanks" -> stringResource(R.string.tanks_label)
    else -> value
}

@Composable
private fun localizedRisk(value: String): String = when (value.uppercase(java.util.Locale.ROOT)) {
    "LOW" -> stringResource(R.string.case_risk_low)
    "HIGH" -> stringResource(R.string.case_risk_high)
    "MEDIUM", "MODERATE" -> stringResource(R.string.case_risk_medium)
    "CRITICAL" -> stringResource(R.string.case_risk_critical)
    else -> value
}
