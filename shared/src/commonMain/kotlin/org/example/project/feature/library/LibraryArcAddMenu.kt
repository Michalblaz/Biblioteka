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
import androidx.compose.ui.unit.dp

private data class ArcAction(
    val title: String,
    val icon: ImageVector,
    val x: Int,
    val y: Int,
    val click: () -> Unit,
)

/**
 * Full-screen, modal overlay with a fixed-position FAB.
 * Items follow a gentle arc above and to the left of the FAB.
 * It deliberately lives outside Scaffold.floatingActionButton so the scrim can
 * dismiss on an outside tap and the action labels can never move the main FAB.
 */
@Composable
internal fun LibraryArcAddMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onManual: () -> Unit,
    onIsbn: () -> Unit,
    onPhoto: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val navigationInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f,
        animationSpec = tween(durationMillis = 230),
        label = "Rozwijanie dodawania",
    )
    val actions = listOf(
        ArcAction("Ręcznie", Icons.Outlined.Edit, -8, -212, onManual),
        ArcAction("ISBN", Icons.Outlined.QrCodeScanner, -48, -155, onIsbn),
        ArcAction("Okładka", Icons.Outlined.CameraAlt, -78, -91, onPhoto),
    )

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = expanded,
            modifier = Modifier.fillMaxSize(),
            enter = fadeIn(animationSpec = tween(190)),
            exit = fadeOut(animationSpec = tween(150)),
        ) {
            val interaction = remember { MutableInteractionSource() }
            Box(
                Modifier.fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.42f))
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                    ) { onExpandedChange(false) },
            )
        }

        Box(
            modifier = Modifier.align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 88.dp + navigationInset)
                .size(56.dp),
            contentAlignment = Alignment.BottomEnd,
        ) {
            actions.forEachIndexed { index, item ->
                AnimatedVisibility(
                    visible = expanded,
                    modifier = Modifier.align(Alignment.BottomEnd)
                        .offset(x = item.x.dp, y = item.y.dp),
                    enter = fadeIn(tween(180, delayMillis = index * 45)) +
                        scaleIn(
                            initialScale = 0.72f,
                            transformOrigin = TransformOrigin(1f, 1f),
                            animationSpec = tween(230, delayMillis = index * 45),
                        ) +
                        slideInVertically(
                            initialOffsetY = { it / 3 },
                            animationSpec = tween(230, delayMillis = index * 45),
                        ),
                    exit = fadeOut(tween(110)) +
                        scaleOut(targetScale = 0.8f, animationSpec = tween(130)),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            tonalElevation = 3.dp,
                            shadowElevation = 3.dp,
                        ) {
                            Text(
                                item.title,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                        SmallFloatingActionButton(
                            onClick = {
                                onExpandedChange(false)
                                item.click()
                            },
                            shape = CircleShape,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Icon(item.icon, contentDescription = item.title)
                        }
                    }
                }
            }

            FloatingActionButton(
                onClick = { onExpandedChange(!expanded) },
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(
                    Icons.Outlined.Add,
                    contentDescription = if (expanded) "Zamknij menu" else "Dodaj książkę",
                    modifier = Modifier.rotate(rotation),
                )
            }
        }
    }
}
