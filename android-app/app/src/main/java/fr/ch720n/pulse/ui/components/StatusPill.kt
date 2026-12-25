package fr.ch720n.pulse.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.ch720n.pulse.model.ConnectionStatus
import fr.ch720n.pulse.ui.theme.PulseColors

@Composable
fun StatusPill(
    status: ConnectionStatus,
    isDemoMode: Boolean,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val bg = when (status) {
        ConnectionStatus.CONNECTED -> PulseColors.SuccessContainer
        ConnectionStatus.CONNECTING -> PulseColors.WarningContainer
        ConnectionStatus.DISCONNECTED, ConnectionStatus.ERROR -> PulseColors.WarningContainer
    }
    val fg = when (status) {
        ConnectionStatus.CONNECTED -> PulseColors.OnSuccessContainer
        ConnectionStatus.CONNECTING -> PulseColors.OnWarningContainer
        ConnectionStatus.DISCONNECTED, ConnectionStatus.ERROR -> PulseColors.OnWarningContainer
    }
    val icon = when (status) {
        ConnectionStatus.CONNECTED -> Icons.Rounded.BluetoothConnected
        ConnectionStatus.CONNECTING -> Icons.Rounded.BluetoothSearching
        ConnectionStatus.DISCONNECTED, ConnectionStatus.ERROR -> Icons.Rounded.BluetoothDisabled
    }
    val label = when {
        isDemoMode -> if (compact) "Aperçu" else "Tandem v2 • Aperçu"
        status == ConnectionStatus.CONNECTED -> if (compact) "Connecté" else "Tandem v2 • Connecté"
        status == ConnectionStatus.CONNECTING -> if (compact) "Connexion…" else "Reconnexion…"
        status == ConnectionStatus.ERROR -> if (compact) "Erreur" else "Déconnecté • Erreur"
        else -> if (compact) "Déconnecté" else "Déconnecté • Reconnexion…"
    }

    Surface(
        modifier = modifier.then(
            if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
        ),
        shape = RoundedCornerShape(999.dp),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = fg
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
