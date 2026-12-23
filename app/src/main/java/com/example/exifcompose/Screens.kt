package com.example.exifcompose

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewerScreen(vm: MainViewModel, onPickClick: () -> Unit) {
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onPickClick,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.pick_image))
                }
                Button(
                    onClick = { vm.startEdit() },
                    enabled = vm.values != null && vm.canEdit,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.edit_tags))
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                val bitmap = vm.bitmap
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            TagList(vm)
        }
    }
}

@Composable
private fun TagList(vm: MainViewModel) {
    val values = vm.values
    if (values == null) {
        Text(stringResource(R.string.no_image))
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = stringResource(R.string.exif_header),
            style = MaterialTheme.typography.titleMedium
        )
        TagText(R.string.tag_date, values.date)
        TagText(R.string.tag_lat, values.latitude?.let { formatCoordinate(it) })
        TagText(R.string.tag_lon, values.longitude?.let { formatCoordinate(it) })
        TagText(R.string.tag_make, values.make)
        TagText(R.string.tag_model, values.model)

        if (!vm.canEdit) {
            Text(
                text = stringResource(R.string.err_format_unsupported),
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun TagText(label: Int, value: String?) {
    val text = value ?: stringResource(R.string.empty_value)
    Text(stringResource(label) + ": " + text)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditScreen(vm: MainViewModel) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.edit_title)) },
                navigationIcon = {
                    IconButton(onClick = { vm.cancelEdit() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cancel)
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            InputField(
                value = vm.dateText,
                onChange = {
                    vm.dateText = it
                    vm.dateError = null
                },
                label = R.string.hint_date,
                error = vm.dateError,
                hint = R.string.hint_date_format
            )
            InputField(
                value = vm.latText,
                onChange = {
                    vm.latText = it
                    vm.latError = null
                },
                label = R.string.hint_lat,
                error = vm.latError
            )
            InputField(
                value = vm.lonText,
                onChange = {
                    vm.lonText = it
                    vm.lonError = null
                },
                label = R.string.hint_lon,
                error = vm.lonError
            )
            InputField(
                value = vm.makeText,
                onChange = { vm.makeText = it },
                label = R.string.hint_make
            )
            InputField(
                value = vm.modelText,
                onChange = { vm.modelText = it },
                label = R.string.hint_model
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { vm.cancelEdit() },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.cancel))
                }
                Button(
                    onClick = { vm.save() },
                    enabled = !vm.isSaving,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.save))
                }
            }
        }
    }
}

@Composable
private fun InputField(
    value: String,
    onChange: (String) -> Unit,
    label: Int,
    error: Int? = null,
    hint: Int? = null
) {
    val bottomText = error ?: hint

    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(label)) },
        supportingText = {
            if (bottomText != null) {
                Text(stringResource(bottomText))
            }
        },
        isError = error != null,
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}
