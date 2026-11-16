package org.example.project.feature.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/**
 * A user-requested arced, Material-3-styled FAB menu (rather than the standard
 * vertically stacked Material 3 FAB Menu). All action hit targets are children
 * of the FULL-SCREEN parent, never offset outside a 56dp FAB-sized parent.
 *
 * Keep actions within the screen bounds and clear of the bottom navigation.
 */
private data class ArcAction(
    val label: String,
    val icon: ImageVector,
    val shiftEnd: Int,
    val shiftUp: Int,
    val onClick: () -> Unit,
)

@Composable
internal fun LibraryArcAddMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onManual: () -> Unit,
    onIsbn: () -> Unit,
    onPhoto: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val fabBottom = 88.dp + bottomInset
    val fabRotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f,
        animationSpec = tween(durationMillis = 230),
        label = "Obrót przycisku dodawania",
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // The scrim intercepts only outside taps while the menu is expanded.
        AnimatedVisibility(
            visible = expanded,
            modifier = Modifier.fillMaxSize(),
            enter = fadeIn(animationSpec = tween(180)),
            exit = fadeOut(animationSpec = tween(140)),
        ) {
            val interaction = remember { MutableInteractionSource() }
            Box(
                Modifier.fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.38f))
                    .clickable(interactionSource = interaction, indication = null) {
                        onExpandedChange(false)
                    },
            )
        }

        // Compact positioning keeps the action labels visible on narrow phones.
        val compact = maxWidth < 360.dp || maxHeight < 500.dp
        val options = if (compact) listOf(
            ArcAction("Ręcznie", Icons.Outlined.Edit, 38, 188, onManual),
            ArcAction("ISBN", Icons.Outlined.QrCodeScanner, 22, 126, onIsbn),
            ArcAction("Okładka", Icons.Outlined.CameraAlt, 0, 65, onPhoto),
        ) else listOf(
            ArcAction("Ręcznie", Icons.Outlined.Edit, 56, 220, onManual),
            ArcAction("ISBN", Icons.Outlined.QrCodeScanner, 30, 145, onIsbn),
            ArcAction("Okładka", Icons.Outlined.CameraAlt, 6, 73, onPhoto),
        )

        options.forEachIndexed { index, action ->
            // The row is measured INSIDE the full-screen parent. Its 48dp circle
            // and its text label share a single, accessible touch action.
            AnimatedVisibility(
                visible = expanded,
                modifier = Modifier.align(Alignment.BottomEnd)
                    .padding(
                        end = 16.dp + action.shiftEnd.dp,
                        bottom = fabBottom + action.shiftUp.dp,
                    ),
                enter = fadeIn(animationSpec = tween(170, delayMillis = index * 45)) +
                    scaleIn(
                        initialScale = 0.76f,
                        transformOrigin = TransformOrigin(1f, 1f),
                        animationSpec = tween(230, delayMillis = index * 45),
                    ) + slideInVertically(
                        initialOffsetY = { it / 4 },
                        animationSpec = tween(220, delayMillis = index * 45),
                    ),
                exit = fadeOut(animationSpec = tween(110)) +
                    scaleOut(targetScale = 0.85f, animationSpec = tween(130)),
            ) {
                Row(
                    modifier = Modifier
                        .clickable(role = Role.Button) {
                            onExpandedChange(false)
                            action.onClick()
                        }
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        tonalElevation = 3.dp,
                        shadowElevation = 3.dp,
                    ) {
                        Text(
                            action.label,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        tonalElevation = 3.dp,
                        shadowElevation = 5.dp,
                    ) {
                        Box(
                            modifier = Modifier.size(48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                action.icon,
                                contentDescription = null,
                                modifier = Modifier.size(23.dp),
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { onExpandedChange(!expanded) },
            modifier = Modifier.align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = fabBottom),
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ) {
            Icon(
                Icons.Outlined.Add,
                contentDescription = if (expanded) "Zamknij menu" else "Dodaj książkę",
                modifier = Modifier.rotate(fabRotation),
            )
        }
    }
}
