package com.sahur.app.ui.shell

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import com.sahur.app.ui.design.ActionButton
import com.sahur.app.ui.design.Corner
import com.sahur.app.ui.design.Field
import com.sahur.app.ui.design.Type
import com.sahur.app.ui.resources.*
import com.sahur.app.ui.theme.DarkSurface
import com.sahur.app.ui.theme.LightText
import org.jetbrains.compose.resources.stringResource

@Composable
fun NameDialog(Title: String, Initial: String, OnClose: () -> Unit, OnName: (String) -> Unit) {

	var Name by remember { mutableStateOf(Initial) }
	val Focus = remember { FocusRequester() }

	fun Finish() {

		if (Name.isBlank()) return
		OnClose()
		OnName(Name.trim())

	}

	LaunchedEffect(Unit) { Focus.requestFocus() }
	AlertDialog(
		onDismissRequest = OnClose, containerColor = DarkSurface, shape = Corner.Menu,
		title = { Text(Title, color = LightText, style = Type.Title) },
		text = { Field(Name, stringResource(Res.string.local_playlist_name_hint), Modifier.fillMaxWidth(), Symbol = null, Focus = Focus, OnSubmit = ::Finish) { Name = it } },
		confirmButton = { ActionButton(stringResource(Res.string.common_confirm), IsPrimary = true, IsEnabled = Name.isNotBlank(), OnClick = ::Finish) },
		dismissButton = { ActionButton(stringResource(Res.string.cancel), OnClick = OnClose) },
	)

}
