package com.kreedaankana.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.kreedaankana.model.Sport
import com.kreedaankana.navigation.Screen
import com.kreedaankana.ui.components.*
import com.kreedaankana.ui.theme.*
import com.kreedaankana.viewmodel.MainViewModel

// ── Leaderboard ───────────────────────────────────────────────────────────────
@Composable
fun LeaderboardScreen(viewModel: MainViewModel) {
    val leaderboard by viewModel.leaderboard.collectAsState()
    val results     by viewModel.results.collectAsState()
    var filterSport by remember { mutableStateOf<Sport?>(null) }
    var showResults by remember { mutableStateOf(false) }

    val filtered = if (filterSport == null) leaderboard
    else leaderboard.filter { it.sport == filterSport!!.name }

    Column(Modifier.fillMaxSize()) {
        GradientHeader {
            Text("Village Rankings", style = MaterialTheme.typography.headlineSmall,
                color = Color.White, fontWeight = FontWeight.ExtraBold)
            Text("Live standings · updates in real-time", style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(0.75f))
        }

        // Tab: Rankings / Recent Results
        TabRow(
            selectedTabIndex = if (showResults) 1 else 0,
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Tab(selected = !showResults, onClick = { showResults = false },
                text = { Text("🏆 Rankings", fontWeight = FontWeight.Bold) })
            Tab(selected = showResults, onClick = { showResults = true },
                text = { Text("📊 Match Results", fontWeight = FontWeight.Bold) })
        }

        if (!showResults) {
            // Sport filter chips
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filterSport == null,
                    onClick  = { filterSport = null },
                    label    = { Text("All", fontWeight = FontWeight.Bold) },
                    colors   = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SportGreenMid, selectedLabelColor = Color.White)
                )
                Sport.values().forEach { sport ->
                    FilterChip(
                        selected = filterSport == sport,
                        onClick  = { filterSport = sport },
                        label    = { Text(sport.emoji, fontSize = 16.sp) }
                    )
                }
            }

            if (filtered.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("🏆", fontSize = 64.sp)
                        Spacer(Modifier.height(12.dp))
                        Text("No teams yet", style = MaterialTheme.typography.titleMedium)
                        Text("Register and play to appear here", style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(0.5f))
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.teamId }) { entry ->
                        LeaderboardRow(entry)
                    }
                }
            }
        } else {
            // Recent results as "notifications/posts"
            if (results.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("📊", fontSize = 64.sp)
                        Spacer(Modifier.height(12.dp))
                        Text("No results posted yet", style = MaterialTheme.typography.titleMedium)
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(results, key = { it.id }) { result ->
                        // Rankings notification card
                        Card(
                            modifier  = Modifier.fillMaxWidth(),
                            shape     = RoundedCornerShape(14.dp),
                            elevation = CardDefaults.cardElevation(3.dp),
                            colors    = CardDefaults.cardColors(
                                containerColor = if (result.isDraw)
                                    MaterialTheme.colorScheme.surfaceVariant
                                else MaterialTheme.colorScheme.surface
                            )
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        val sport = try { com.kreedaankana.model.Sport.valueOf(result.sport) }
                                            catch (e: Exception) { com.kreedaankana.model.Sport.CRICKET }
                                        Text("${sport.emoji} ${sport.displayName}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold)
                                    }
                                    Text(result.date, style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface.copy(0.5f))
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(result.team1Name, fontWeight = if (!result.isDraw && result.winnerName == result.team1Name) FontWeight.ExtraBold else FontWeight.Normal,
                                            color = if (!result.isDraw && result.winnerName == result.team1Name) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                                        Text(result.team1Score, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black,
                                            color = if (!result.isDraw && result.winnerName == result.team1Name) SportOrange else MaterialTheme.colorScheme.onSurface)
                                    }
                                    Text("VS", style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface.copy(0.4f), fontWeight = FontWeight.Black)
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(result.team2Name, fontWeight = if (!result.isDraw && result.winnerName == result.team2Name) FontWeight.ExtraBold else FontWeight.Normal,
                                            color = if (!result.isDraw && result.winnerName == result.team2Name) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                                        Text(result.team2Score, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black,
                                            color = if (!result.isDraw && result.winnerName == result.team2Name) SportOrange else MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = if (result.isDraw) MaterialTheme.colorScheme.secondaryContainer else SportGreenSurface,
                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                ) {
                                    Text(
                                        if (result.isDraw) "🤝 Match Drawn — both teams earn a draw"
                                        else "🏆 ${result.winnerName} wins! (+1 Win in Rankings)",
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (result.isDraw) MaterialTheme.colorScheme.onSecondaryContainer else SportGreenMid,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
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

// ── Profile ───────────────────────────────────────────────────────────────────
@Composable
fun ProfileScreen(viewModel: MainViewModel, navController: NavController) {
    val teamId    by viewModel.currentTeamId.collectAsState()
    val teamName  by viewModel.currentTeamName.collectAsState()
    val village   by viewModel.currentVillage.collectAsState()
    val sport     by viewModel.currentSport.collectAsState()
    val captain   by viewModel.captainName.collectAsState()

    // Live stats from leaderboard (updated via Firestore in real-time)
    val myEntry by viewModel.myLeaderboardEntry.collectAsState()

    var showLogoutDialog by remember { mutableStateOf(false) }
    var showAddTeamDialog by remember { mutableStateOf(false) }

    // Logout confirmation dialog
    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            icon = { Text("👋", fontSize = 32.sp) },
            title = { Text("Log Out?", fontWeight = FontWeight.ExtraBold) },
            text = { Text("You will need to register a team again to use the app.") },
            confirmButton = {
                Button(
                    onClick = { viewModel.logout(); showLogoutDialog = false },
                    colors  = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Log Out") }
            },
            dismissButton = {
                OutlinedButton(onClick = { showLogoutDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Add another team dialog
    if (showAddTeamDialog) {
        AlertDialog(
            onDismissRequest = { showAddTeamDialog = false },
            icon = { Text("➕", fontSize = 32.sp) },
            title = { Text("Register Another Team", fontWeight = FontWeight.ExtraBold) },
            text = { Text("This will take you to the registration screen to add a new team. Your current team data is preserved.") },
            confirmButton = {
                Button(onClick = {
                    showAddTeamDialog = false
                    // Navigate to onboarding as sheet — we trigger logout then re-register
                    // The cleanest approach is to show the onboarding form as a dialog
                    // For now we route user to registration by logging out
                    viewModel.logout()
                }) { Text("Continue") }
            },
            dismissButton = {
                OutlinedButton(onClick = { showAddTeamDialog = false }) { Text("Cancel") }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        GradientHeader {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top) {
                Column(horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)) {
                    Text(
                        try { Sport.valueOf(sport).emoji } catch (e: Exception) { "🏟️" },
                        fontSize = 56.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(teamName.ifEmpty { "My Team" }, style = MaterialTheme.typography.headlineSmall,
                        color = Color.White, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                    Text(village, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(0.75f))
                    Text("Captain: $captain", style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(0.6f))
                }
                // Logout button in top-right of header
                IconButton(onClick = { showLogoutDialog = true }) {
                    Icon(Icons.Default.Logout, contentDescription = "Logout",
                        tint = Color.White.copy(0.85f))
                }
            }
        }

        Column(Modifier.padding(20.dp)) {
            // Live Stats row — sourced from Firestore leaderboard
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                StatCard("Rank",   myEntry?.let { "#${it.rank}" } ?: "—",  "🏅")
                StatCard("Wins",   "${myEntry?.wins ?: 0}",                "🏆")
                StatCard("Draws",  "${myEntry?.draws ?: 0}",               "🤝")
                StatCard("Losses", "${myEntry?.losses ?: 0}",              "📉")
            }
            Spacer(Modifier.height(20.dp))

            // Team info
            SectionHeader("Team Info", Icons.Default.Group)
            Spacer(Modifier.height(12.dp))

            InfoRow(Icons.Default.Group, "Team Name", teamName)
            InfoRow(Icons.Default.LocationOn, "Village", village)
            InfoRow(
                Icons.Default.SportsCricket, "Primary Sport",
                try { "${Sport.valueOf(sport).emoji} ${Sport.valueOf(sport).displayName}" }
                catch (e: Exception) { sport }
            )

            Spacer(Modifier.height(24.dp))
            SectionHeader("Quick Actions", Icons.Default.Bolt)
            Spacer(Modifier.height(12.dp))

            InfoCard("📅 Book a Slot",
                "Go to Calendar → tap any green (Free) cell or use the + button to reserve your time.")
            Spacer(Modifier.height(8.dp))
            InfoCard("⚔️ Post a Challenge",
                "Head to Challenge Board → tap + to post an open challenge. Other teams can accept it!")
            Spacer(Modifier.height(8.dp))
            InfoCard("📊 Post Results",
                "After your match, go to Score Wall → + to record the final score. Rankings update live!")

            Spacer(Modifier.height(24.dp))
            SectionHeader("Account", Icons.Default.ManageAccounts)
            Spacer(Modifier.height(12.dp))

            // Register additional team button
            OutlinedButton(
                onClick  = { showAddTeamDialog = true },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape    = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.GroupAdd, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Register Another Team", fontWeight = FontWeight.SemiBold)
            }

            Spacer(Modifier.height(12.dp))

            // Logout button
            OutlinedButton(
                onClick  = { showLogoutDialog = true },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape    = RoundedCornerShape(12.dp),
                colors   = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                border   = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error)
            ) {
                Icon(Icons.Default.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Log Out", fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, emoji: String) {
    Card(
        shape  = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SportGreenSurface),
        modifier = Modifier.width(80.dp)
    ) {
        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(emoji, fontSize = 20.sp)
            Text(value, style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold, color = SportGreen)
            Text(label, style = MaterialTheme.typography.labelSmall, color = SportGreenMid,
                textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun InfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String, value: String
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = SportGreenMid, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(0.5f))
            Text(value.ifEmpty { "—" }, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun InfoCard(title: String, description: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape    = RoundedCornerShape(12.dp),
        colors   = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(description, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(0.7f))
        }
    }
}
