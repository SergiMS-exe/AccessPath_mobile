package org.s3m4su.accesspath.accessibility

import androidx.compose.runtime.Composable

/** True mientras hay un lector de pantalla explorando (TalkBack o VoiceOver). */
@Composable
expect fun rememberScreenReaderEnabled(): Boolean
