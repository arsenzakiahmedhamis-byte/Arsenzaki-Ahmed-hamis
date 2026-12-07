package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.KurmukWoredaRepository

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
  userDisplayName: String? = null,
  onNavigateToGeography: () -> Unit,
  onNavigateToMinerals: () -> Unit,
  onNavigateToKebeles: () -> Unit,
  onNavigateToCulture: () -> Unit,
  onNavigateToAiAssistant: () -> Unit,
  onNavigateToNotes: () -> Unit,
  onSignOut: () -> Unit
) {
  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(KurmukWoredaRepository.woredaTitle, fontWeight = FontWeight.Bold) },
        actions = {
          IconButton(
            onClick = onSignOut,
            modifier = Modifier.testTag("sign_out_button")
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Logout,
              contentDescription = "ውጣ (Sign out)"
            )
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
      )
    }
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .verticalScroll(rememberScrollState())
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      // Hero Banner
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(20.dp))
          .background(
            Brush.linearGradient(
              colors = listOf(
                MaterialTheme.colorScheme.primary,
                MaterialTheme.colorScheme.primaryContainer
              )
            )
          )
          .padding(24.dp)
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = if (!userDisplayName.isNullOrBlank()) {
              "ሰላም $userDisplayName፣ እንኳን ወደ ኩሪሙክ ወረዳ መተግበሪያ በደህና መጡ!"
            } else {
              "እንኳን ወደ ኩሪሙክ ወረዳ መተግበሪያ በደህና መጡ!"
            },
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onPrimary,
            fontWeight = FontWeight.Bold
          )
          Text(
            text = KurmukWoredaRepository.regionInfo,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = KurmukWoredaRepository.borderInfo,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
          )
        }
      }

      Text(
        text = "የወረዳው ዋና ዋና መረጃዎች ማሰሻ",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 4.dp)
      )

      // Navigation Cards Grid / List
      MenuCard(
        title = "ገጽታ፣ ስፋት እና ጉለ ተራራ",
        description = "የወረዳው ስፋት (2,845 ካሜ)፣ መልክዓ ምድራዊ ገጽታ፣ የጉለ ተራራ ታሪክ እና ወንዞች ብዛት",
        icon = Icons.Default.Terrain,
        onClick = onNavigateToGeography
      )

      MenuCard(
        title = "ማዕድናት እና የሚገኙበት ቦታዎች",
        description = "የወርቅ ማዕድን ማምረቻዎች፣ የደለል ወርቅ እና ሌሎች የተፈጥሮ ሃብቶች",
        icon = Icons.Default.Diamond,
        onClick = onNavigateToMinerals
      )

      MenuCard(
        title = "ቀበሌዎች እና ወንዞች ዝርዝር",
        description = "በወረዳው ስር ያሉ ቀበሌዎች፣ የቱማት፣ ዳቡስ ወንዞች እና ሌሎችም",
        icon = Icons.Default.WaterDrop,
        onClick = onNavigateToKebeles
      )

      MenuCard(
        title = "ህዝብ አኗኗር፣ አመጋገብ እና ባህል",
        description = "የአኗኗር ዘይቤ፣ ባህላዊ ምግቦች፣ የጋብቻ ስርዓት፣ የሀዘን ስነስርዓት እና እንግዳ አቀባበል",
        icon = Icons.Default.People,
        onClick = onNavigateToCulture
      )

      MenuCard(
        title = "የኩሪሙክ ወረዳ AI ረዳት",
        description = "ስለ ወረዳው ማንኛውንም ጥያቄ በሰው ሰራሽ አስተዋይነት (AI) ይጠይቁ",
        icon = Icons.Default.SmartToy,
        onClick = onNavigateToAiAssistant
      )

      MenuCard(
        title = "የእኔ ማስታወሻዎች (Cloud Notes)",
        description = "በጉግል መለያዎ በክላውድ (Firestore) የሚቀመጡ የግል ማስታወሻዎች እና የ AI ምላሾች",
        icon = Icons.Default.NoteAlt,
        onClick = onNavigateToNotes,
        modifier = Modifier.testTag("notes_menu_card")
      )
    }
  }
}

@Composable
fun MenuCard(
  title: String,
  description: String,
  icon: ImageVector,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  Card(
    onClick = onClick,
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(
      containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    )
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(56.dp)
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = icon,
            contentDescription = title,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(28.dp)
          )
        }
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = description,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
      Icon(
        imageVector = Icons.Default.ChevronRight,
        contentDescription = "ዝርዝር",
        tint = MaterialTheme.colorScheme.primary
      )
    }
  }
}
