package cz.skolnicek.app.ui.components

import cz.skolnicek.app.R

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.skolnicek.app.data.model.Activity
import cz.skolnicek.app.data.model.ActivityIcon
import cz.skolnicek.app.data.model.SubjectColors
import cz.skolnicek.app.ui.theme.isDarkSurface

fun ActivityIcon.vector(): ImageVector = when (this) {
    ActivityIcon.SPORT -> Icons.Rounded.SportsSoccer
    ActivityIcon.MUSIC -> Icons.Rounded.MusicNote
    ActivityIcon.ART -> Icons.Rounded.Palette
    ActivityIcon.CLUB -> Icons.Rounded.Groups
    ActivityIcon.SCHOOL -> Icons.Rounded.School
    ActivityIcon.OTHER -> Icons.Rounded.Star
}

@Composable
fun ActivityCard(
    activity: Activity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = SubjectColors.paletteForHue(activity.color)
    val dark = isDarkSurface()
    val container = Color(if (dark) palette.darkContainer else palette.lightContainer)
    val content = Color(if (dark) palette.darkContent else palette.lightContent)
    Card(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = container),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.width(48.dp)) {
                Text(
                    activity.start,
                    style = MaterialTheme.typography.titleSmall.tabular(),
                    color = content,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    activity.end,
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = content.copy(alpha = 0.9f),
                )
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(content.copy(alpha = 0.14f), expressiveShape(activity.name.hashCode())),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    activity.icon.vector(),
                    contentDescription = activity.icon.label,
                    tint = content,
                    modifier = Modifier.size(21.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    activity.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = content,
                    fontWeight = FontWeight.SemiBold,
                )
                val detail = listOf(
                    activity.place,
                    activity.note,
                ).filter { it.isNotBlank() }.joinToString(" · ")
                if (detail.isNotBlank()) {
                    Text(
                        detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = content.copy(alpha = 0.9f),
                    )
                }
                Tag(
                    text = if (activity.date.isBlank()) stringResource(R.string.mimoskolni_kazdy_tyden) else stringResource(R.string.mimoskolni_jednorazove),
                    container = content.copy(alpha = 0.12f),
                    content = content,
                )
            }
        }
    }
}
