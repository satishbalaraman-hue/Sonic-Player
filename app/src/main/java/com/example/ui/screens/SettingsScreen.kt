package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.ui.neumorphic.*
import com.example.viewmodel.MusicViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: MusicViewModel
) {
    val context = LocalContext.current
    val settingsState by viewModel.settings.collectAsState()
    val accentColor by viewModel.accentColor.collectAsState()

    val sharedPrefs = remember(context) { context.getSharedPreferences("music_player_prefs", android.content.Context.MODE_PRIVATE) }
    var selectedFolderPath by remember { mutableStateOf(sharedPrefs.getString("selected_folder_path", null)) }
    var selectedFolderName by remember { mutableStateOf(sharedPrefs.getString("selected_folder_name", null)) }
    var showFolderSelectPromptDialog by remember { mutableStateOf(false) }

    // Storage permissions launcher
    val permissionToRequest = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    // Folder selection activity result launcher
    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (e: Exception) {
                Log.e("SettingsScreen", "Failed to take persistable URI permission", e)
            }
            
            val documentFile = androidx.documentfile.provider.DocumentFile.fromTreeUri(context, uri)
            val folderName = documentFile?.name ?: "Selected Folder"
            val relativePath = getFolderRelativePath(uri)
            
            sharedPrefs.edit().apply {
                putString("selected_folder_uri", uri.toString())
                putString("selected_folder_path", relativePath)
                putString("selected_folder_name", folderName)
                apply()
            }
            selectedFolderPath = relativePath
            selectedFolderName = folderName
            
            Toast.makeText(context, "Folder selected: $folderName", Toast.LENGTH_SHORT).show()
            viewModel.scanMedia(relativePath)
        } else {
            Toast.makeText(context, "No folder selected. Scan cancelled.", Toast.LENGTH_SHORT).show()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            showFolderSelectPromptDialog = true
        } else {
            Toast.makeText(context, "Storage access permission denied. Cannot select specific folder.", Toast.LENGTH_LONG).show()
        }
    }

    val accentColorsList = listOf(
        Pair("Sleek Blue", "#4D77FF"),
        Pair("Red Coral", "#E57373"),
        Pair("Forest Green", "#81C784"),
        Pair("Sun Golden", "#FFB74D"),
        Pair("Sky Clear", "#64B5F6")
    )

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = "Settings",
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = Color(0xFF0E1C2C)
                    )
                },
                navigationIcon = {
                    Box(modifier = Modifier.padding(start = 16.dp)) {
                        NeuButton(
                            onClick = {
                                Toast.makeText(context, "Sonic Audio settings", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.size(40.dp),
                            cornerRadius = 20.dp
                        ) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = "Settings Menu bar",
                                tint = Color(0xFF787587),
                                modifier = Modifier.size(20.dp).align(Alignment.Center)
                            )
                        }
                    }
                },
                actions = {
                    Box(modifier = Modifier.padding(end = 16.dp)) {
                        NeuButton(
                            onClick = {
                                Toast.makeText(context, "Active User Profiler Mode", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.size(40.dp),
                            cornerRadius = 20.dp,
                            accentColor = Color(0xFF5440E2)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountCircle,
                                contentDescription = "Active account tracker",
                                tint = Color(0xFF5440E2),
                                modifier = Modifier.size(22.dp).align(Alignment.Center)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = NeuBackground
                )
            )
        },
        containerColor = NeuBackground
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            Spacer(modifier = Modifier.height(1.dp))

            // Custom Accent section
            Column {
                Text(
                    text = "CUSTOM ACCENT COLOR",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF787587),
                    letterSpacing = 1.5.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                NeuCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp),
                    cornerRadius = 20.dp,
                    offset = 4.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        accentColorsList.forEach { colorPair ->
                            val isSelected = settingsState.accentColorHex.equals(colorPair.second, ignoreCase = true)
                            val parseHexColor = Color(android.graphics.Color.parseColor(colorPair.second))

                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .neuShadow(
                                        cornerRadius = 22.dp,
                                        offset = if (isSelected) 1.dp else 4.dp,
                                        isPressed = isSelected
                                    )
                                    .background(parseHexColor, shape = CircleShape)
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(2.dp, Color.White, CircleShape)
                                        } else Modifier
                                    )
                                    .clickable { viewModel.updateAccentColor(colorPair.second) }
                                    .testTag("accent_${colorPair.first.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Active color indicator",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Audio configuration section
            Column {
                Text(
                    text = "AUDIO",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF787587),
                    letterSpacing = 1.5.sp
                )
                Spacer(modifier = Modifier.height(12.dp))

                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    // Equalizer option card
                    NeuCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(76.dp),
                        cornerRadius = 20.dp,
                        offset = 4.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .neuShadow(cornerRadius = 20.dp, offset = 2.dp)
                                        .background(
                                            brush = Brush.linearGradient(
                                                colors = listOf(Color.White, Color(0xFFEFF3FA))
                                            ),
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Equalizer,
                                        contentDescription = "EQ logo",
                                        tint = accentColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(16.dp))
                                Column {
                                    Text(
                                        text = "Equalizer",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = Color(0xFF0E1C2C)
                                    )
                                    Text(
                                        text = "Custom presets",
                                        color = Color(0xFF787587),
                                        fontSize = 13.sp
                                    )
                                }
                            }

                            // Neumorphic toggle helper
                            NeuSwitch(
                                checked = settingsState.isEqualizerEnabled,
                                onCheckedChange = { viewModel.toggleEqualizer() },
                                accentColor = accentColor,
                                modifier = Modifier.testTag("eq_toggle")
                            )
                        }
                    }

                    // Crossfade duration slider card
                    NeuCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(116.dp),
                        cornerRadius = 20.dp,
                        offset = 4.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .neuShadow(cornerRadius = 20.dp, offset = 2.dp)
                                            .background(
                                                brush = Brush.linearGradient(
                                                    colors = listOf(Color.White, Color(0xFFEFF3FA))
                                                ),
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.GraphicEq,
                                            contentDescription = "Wave graphics",
                                            tint = accentColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(16.dp))
                                    Text(
                                        text = "Crossfade",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = Color(0xFF0E1C2C)
                                    )
                                }
                                Text(
                                    text = "${settingsState.crossfadeSeconds}s",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = accentColor
                                )
                            }

                            // Sliding Crossfade controls
                            Slider(
                                value = settingsState.crossfadeSeconds.toFloat(),
                                onValueChange = { ratio ->
                                    viewModel.updateCrossfade(ratio.toInt())
                                },
                                valueRange = 0f..10f,
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = accentColor,
                                    inactiveTrackColor = Color(0xFFE5EEFF)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("crossfade_slider"),
                                thumb = {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .neuShadow(cornerRadius = 12.dp, offset = 2.dp)
                                            .background(Color.White, shape = CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .background(accentColor, shape = CircleShape)
                                        )
                                    }
                                },
                                track = { sliderState ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .neuShadow(cornerRadius = 4.dp, offset = 1.dp, isPressed = true)
                                            .background(Color(0xFFE5EEFF), shape = RoundedCornerShape(4.dp))
                                    ) {
                                        val fraction = if (sliderState.valueRange.endInclusive > 0f) sliderState.value / sliderState.valueRange.endInclusive else 0f
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .fillMaxWidth(fraction)
                                                .background(
                                                    brush = Brush.horizontalGradient(
                                                        colors = listOf(accentColor.lighten(0.1f), accentColor)
                                                    ),
                                                    shape = RoundedCornerShape(4.dp)
                                                )
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // Storage configuration section
            Column {
                Text(
                    text = "MUSIC STORAGE FOLDER",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF787587),
                    letterSpacing = 1.5.sp
                )
                Spacer(modifier = Modifier.height(12.dp))

                NeuCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight(),
                    cornerRadius = 20.dp,
                    offset = 4.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .neuShadow(cornerRadius = 20.dp, offset = 2.dp)
                                        .background(
                                            brush = Brush.linearGradient(
                                                colors = listOf(Color.White, Color(0xFFEFF3FA))
                                            ),
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Folder,
                                        contentDescription = "Folder logo",
                                        tint = accentColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(16.dp))
                                Column {
                                    Text(
                                        text = selectedFolderName ?: "No Folder Selected",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = Color(0xFF0E1C2C),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (selectedFolderPath != null) "Folder: $selectedFolderPath" else "Scan music from chosen folder only",
                                        color = Color(0xFF787587),
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            NeuButton(
                                onClick = {
                                    val permissionCheck = ContextCompat.checkSelfPermission(context, permissionToRequest)
                                    if (permissionCheck == PackageManager.PERMISSION_GRANTED) {
                                        showFolderSelectPromptDialog = true
                                    } else {
                                        permissionLauncher.launch(permissionToRequest)
                                    }
                                },
                                modifier = Modifier
                                    .width(88.dp)
                                    .height(36.dp),
                                cornerRadius = 10.dp,
                                accentColor = accentColor
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (selectedFolderPath != null) "Change" else "Select",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = accentColor
                                    )
                                }
                            }
                        }
                        
                        if (selectedFolderPath != null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = Color(0xFFE2E7F0), thickness = 1.dp)
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Scan chosen folder now",
                                    fontSize = 13.sp,
                                    color = Color(0xFF787587)
                                )
                                NeuButton(
                                    onClick = {
                                        viewModel.scanMedia(selectedFolderPath)
                                    },
                                    modifier = Modifier
                                        .width(100.dp)
                                        .height(32.dp),
                                    cornerRadius = 8.dp,
                                    accentColor = accentColor
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Scan Now",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = accentColor
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // General description app info card block
            Column {
                Text(
                    text = "GENERAL",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF787587),
                    letterSpacing = 1.5.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                NeuCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .clickable {
                            Toast.makeText(context, "Version 1.0.0 (High Resolution Engine Enabled)", Toast.LENGTH_LONG).show()
                        },
                    cornerRadius = 20.dp,
                    offset = 4.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .neuShadow(cornerRadius = 20.dp, offset = 2.dp)
                                    .background(
                                        brush = Brush.linearGradient(
                                            colors = listOf(Color.White, Color(0xFFEFF3FA))
                                        ),
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = "Specs Info",
                                    tint = accentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            Text(
                                text = "About App",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = Color(0xFF0E1C2C)
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = "Collapse app arrow",
                            tint = Color(0xFF787587),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

        if (showFolderSelectPromptDialog) {
            androidx.compose.ui.window.Dialog(
                onDismissRequest = { showFolderSelectPromptDialog = false }
            ) {
                NeuCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .wrapContentHeight(),
                    cornerRadius = 24.dp,
                    offset = 1.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .neuShadow(cornerRadius = 32.dp, offset = 1.dp)
                                .background(
                                    brush = Brush.linearGradient(
                                        colors = listOf(Color.White, Color(0xFFEFF3FA))
                                    ),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Folder,
                                contentDescription = "Folder location pin",
                                tint = accentColor,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        Text(
                            text = "Select Music Folder",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = Color(0xFF0E1C2C),
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "We will only scan and index audio files from your chosen folder. This guarantees storage privacy and organizes your collection easily.",
                            color = Color(0xFF787587),
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 18.sp
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            NeuButton(
                                onClick = { showFolderSelectPromptDialog = false },
                                modifier = Modifier
                                    .weight(1.5f)
                                    .height(48.dp),
                                cornerRadius = 14.dp,
                                accentColor = accentColor
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Cancel",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        color = Color(0xFF787587)
                                    )
                                }
                            }

                            NeuButton(
                                onClick = {
                                    showFolderSelectPromptDialog = false
                                    try {
                                        folderPickerLauncher.launch(null)
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "System Document UI is disabled or unavailable on this device.", Toast.LENGTH_LONG).show()
                                    }
                                },
                                modifier = Modifier
                                    .weight(2f)
                                    .height(48.dp),
                                cornerRadius = 14.dp,
                                accentColor = accentColor
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Select Folder",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = accentColor
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun getFolderRelativePath(uri: Uri): String? {
    val uriString = uri.toString()
    val decoded = try {
        java.net.URLDecoder.decode(uriString, "UTF-8")
    } catch (e: Exception) {
        uriString
    }
    val split = decoded.split("/tree/").lastOrNull() ?: return null
    val parts = split.split(":")
    return if (parts.size > 1) {
        parts[1]
    } else {
        parts[0]
    }
}
