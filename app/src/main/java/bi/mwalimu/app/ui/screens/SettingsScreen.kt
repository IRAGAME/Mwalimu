package bi.mwalimu.app.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bi.mwalimu.app.data.SettingsRepository
import bi.mwalimu.app.ui.components.BackGlyph
import bi.mwalimu.app.ui.components.PlayGlyph
import bi.mwalimu.app.ui.theme.Cream
import bi.mwalimu.app.ui.theme.ErrorRed
import bi.mwalimu.app.ui.theme.Forest
import bi.mwalimu.app.ui.theme.ForestSoft
import bi.mwalimu.app.ui.theme.Ink
import bi.mwalimu.app.ui.theme.Muted
import bi.mwalimu.app.ui.theme.Outline
import bi.mwalimu.app.ui.theme.Success
import bi.mwalimu.app.ui.theme.SuccessSoft
import bi.mwalimu.app.ui.theme.White

private val goalChoices = listOf(10, 15, 20, 30, 45, 60)

@Composable
fun SettingsScreen(
    settings: SettingsRepository,
    onBack: () -> Unit,
    onNameChanged: (String) -> Unit,
    onPreviewVoice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val profile = remember { settings.profile() }
    var name by remember { mutableStateOf(profile.name) }
    var dailyGoal by remember { mutableStateOf(profile.dailyGoalMinutes) }
    var showNameDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val activity = remember(context) { context.findHostActivity() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Cream)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SettingsIconButton(
                description = "Retour",
                onClick = onBack,
            ) {
                BackGlyph(tint = Ink, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Paramètres",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = Ink,
                )
                Text(
                    text = "Personnalise ton expérience.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = Muted,
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        SettingsSectionLabel("MON PROFIL")
        SettingsCard {
            SettingsRow(
                label = "Nom de l’élève",
                value = name.ifBlank { "Ajouter ton nom" },
                arrow = "›",
                onClick = { showNameDialog = true },
            )
            SettingsDivider()
            SettingsRow(
                label = "Niveau scolaire",
                value = "7e année fondamentale",
                arrow = null,
                onClick = null,
            )
        }

        Spacer(Modifier.height(16.dp))
        SettingsSectionLabel("APPRENTISSAGE")
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(White)
                .border(1.dp, Outline, RoundedCornerShape(16.dp))
                .padding(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Objectif quotidien",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                        color = Ink,
                    )
                    Text(
                        text = "$dailyGoal minutes par jour",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                        color = Muted,
                    )
                }
                Text(
                    text = "Enregistré localement",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                    color = Success,
                )
            }
            Spacer(Modifier.height(10.dp))
            goalChoices.chunked(3).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    row.forEach { minutes ->
                        SettingsGoalChip(
                            minutes = minutes,
                            selected = dailyGoal == minutes,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                dailyGoal = minutes
                                settings.setDailyGoal(minutes)
                            },
                        )
                    }
                }
                Spacer(Modifier.height(5.dp))
            }
            SettingsDivider()
            SettingsInfoRow(
                label = "Mode hors ligne",
                value = "100 % local",
                valueColor = Success,
            )
        }

        Spacer(Modifier.height(16.dp))
        SettingsSectionLabel("TON PROFESSEUR")
        SettingsCard {
            SettingsRow(
                label = "Professeur",
                value = "MWALIMU",
                arrow = null,
                onClick = null,
            )
            SettingsDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onPreviewVoice)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Voix du professeur",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = Ink,
                    )
                    Text(
                        text = "Une voix locale réelle",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                        color = Muted,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(ForestSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    PlayGlyph(tint = Forest, modifier = Modifier.size(15.dp))
                }
            }
            SettingsDivider()
            SettingsInfoRow(
                label = "Professeure Amina",
                value = "Bientôt disponible",
                valueColor = Muted,
            )
        }

        Spacer(Modifier.height(16.dp))
        SettingsSectionLabel("PRÉFÉRENCES")
        SettingsCard {
            SettingsRow(
                label = "Langue",
                value = "Français",
                arrow = null,
                onClick = null,
            )
            SettingsDivider()
            SettingsInfoRow(
                label = "Kirundi",
                value = "À venir",
                valueColor = Muted,
            )
            SettingsDivider()
            SettingsInfoRow(
                label = "Contenu",
                value = "Manuels officiels locaux",
                valueColor = Forest,
            )
        }

        Spacer(Modifier.height(16.dp))
        SettingsSectionLabel("DONNÉES")
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(White)
                .border(1.dp, Outline, RoundedCornerShape(16.dp))
                .padding(12.dp),
        ) {
            Text(
                text = "Réinitialiser le profil",
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                color = ErrorRed,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { showResetDialog = true }
                    .padding(vertical = 6.dp),
            )
            Text(
                text = "Le prénom, le niveau et l’objectif seront effacés. La progression et les scores restent conservés.",
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp, lineHeight = 12.sp),
                color = Muted,
            )
        }

        Spacer(Modifier.height(22.dp))
        Text(
            text = "MWALIMU · Version 1.0",
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
            color = Color(0xFF94A3B8),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
    }

    if (showNameDialog) {
        var draft by remember { mutableStateOf(name) }
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            title = { Text("Nom de l’élève") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Prénom ou pseudonyme") },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Forest,
                        unfocusedBorderColor = Outline,
                        cursorColor = Forest,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = draft.isNotBlank(),
                    onClick = {
                        val value = draft.trim()
                        settings.saveStudent(value, profile.level)
                        name = value
                        onNameChanged(value)
                        showNameDialog = false
                        activity?.recreate()
                    },
                ) {
                    Text("Enregistrer", color = Forest)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) {
                    Text("Annuler", color = Muted)
                }
            },
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Réinitialiser le profil ?") },
            text = {
                Text(
                    "Le prénom, le niveau et l’objectif quotidien seront effacés. " +
                        "La progression des cours et les scores restent conservés.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        settings.resetProfile()
                        showResetDialog = false
                        activity?.recreate()
                    },
                ) {
                    Text("Réinitialiser", color = ErrorRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Annuler", color = Muted)
                }
            },
        )
    }
}

@Composable
private fun SettingsIconButton(
    description: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(White)
            .border(1.dp, Outline, RoundedCornerShape(12.dp))
            .semantics { contentDescription = description }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
        ),
        color = Muted,
        modifier = Modifier.padding(start = 4.dp, bottom = 7.dp),
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(White)
            .border(1.dp, Outline, RoundedCornerShape(16.dp)),
    ) {
        content()
    }
}

@Composable
private fun SettingsRow(
    label: String,
    value: String,
    arrow: String?,
    onClick: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick)
                else Modifier
            )
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
            color = Ink,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
            color = Muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.End,
        )
        if (arrow != null) {
            Spacer(Modifier.width(5.dp))
            Text(
                text = arrow,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp),
                color = Color(0xFF94A3B8),
            )
        }
    }
}

@Composable
private fun SettingsInfoRow(
    label: String,
    value: String,
    valueColor: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
            color = Ink,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SettingsDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .height(1.dp)
            .background(Color(0xFFF1F5F9)),
    )
}

@Composable
private fun SettingsGoalChip(
    minutes: Int,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Text(
        text = "$minutes min",
        style = MaterialTheme.typography.labelMedium.copy(
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
        ),
        color = if (selected) White else Muted,
        textAlign = TextAlign.Center,
        modifier = modifier
            .height(32.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) Forest else White)
            .border(
                width = 1.dp,
                color = if (selected) Forest else Outline,
                shape = RoundedCornerShape(18.dp),
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
    )
}

private fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}
