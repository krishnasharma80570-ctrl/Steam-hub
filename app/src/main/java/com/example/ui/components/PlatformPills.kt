package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.*

data class ProviderItem(
    val name: String,
    val brandColor: Color,
    val iconLabel: String
)

@Composable
fun PlatformPills(
    selectedProvider: String?,
    onProviderSelected: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val providers = listOf(
        ProviderItem("All", DefaultGold, "✨ All"),
        ProviderItem("Netflix", NetflixRed, "N Netflix"),
        ProviderItem("Prime Video", PrimeBlue, "Prime"),
        ProviderItem("Disney+", DisneyBlue, "Disney+"),
        ProviderItem("Crunchyroll", CrunchyrollOrange, "Crunchy"),
        ProviderItem("HBO Max", HboMaxPurple, "Max")
    )

    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .testTag("platform_pills_row"),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
    ) {
        items(providers) { provider ->
            val isSelected = (selectedProvider == provider.name) || (selectedProvider == null && provider.name == "All")

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (isSelected) provider.brandColor else DarkSurfaceCard
                    )
                    .clickable {
                        if (provider.name == "All") {
                            onProviderSelected("All")
                        } else {
                            onProviderSelected(provider.name)
                        }
                    }
                    .padding(horizontal = 18.dp, vertical = 10.dp)
                    .testTag("pill_${provider.name.lowercase().replace(" ", "_")}"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = provider.iconLabel,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.8f)
                        )
                    )
                }
            }
        }
    }
}
