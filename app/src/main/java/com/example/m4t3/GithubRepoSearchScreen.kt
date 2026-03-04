package com.example.m4t3

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class GithubRepo(
    val id: Long,
    val full_name: String,
    val description: String? = null,
    val stargazers_count: Int,
    val language: String? = null,
)

class GithubReposDataSource(private val context: Context) {
    private val gson = Gson()

    suspend fun loadRepos(): List<GithubRepo> = withContext(Dispatchers.IO) {
        val raw = context.assets.open("github_repos.json").bufferedReader().use { it.readText() }
        val listType = object : TypeToken<List<GithubRepo>>() {}.type
        gson.fromJson<List<GithubRepo>>(raw, listType)
    }
}

class GithubSearchUseCase(private val dataSource: GithubReposDataSource) {
    private var cache: List<GithubRepo>? = null

    suspend fun search(query: String): List<GithubRepo> = withContext(Dispatchers.Default) {
        delay(350)

        val repos = cache ?: dataSource.loadRepos().also { cache = it }
        val trimmedQuery = query.trim()

        if (trimmedQuery.isBlank()) {
            emptyList()
        } else {
            val q = trimmedQuery.lowercase()
            repos
                .asSequence()
                .filter {
                    it.full_name.lowercase().contains(q) ||
                        (it.description?.lowercase()?.contains(q) == true) ||
                        (it.language?.lowercase()?.contains(q) == true)
                }
                .sortedByDescending { it.stargazers_count }
                .take(30)
                .toList()
        }
    }
}

fun <T> CoroutineScope.debounce(
    waitMs: Long = 500L,
    destinationFunction: (T) -> Unit,
): (T) -> Unit {
    var debounceJob: Job? = null
    return { param: T ->
        debounceJob?.cancel()
        debounceJob = launch {
            delay(waitMs)
            destinationFunction(param)
        }
    }
}

@Composable
fun GithubRepoSearchScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val searchUseCase = remember { GithubSearchUseCase(GithubReposDataSource(context)) }

    var query by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    val results = remember { mutableStateListOf<GithubRepo>() }

    var searchJob by remember { mutableStateOf<Job?>(null) }

    val debouncedSearch = remember(scope) {
        scope.debounce<String>(waitMs = 500L) { nextQuery ->
            searchJob?.cancel()
            searchJob = scope.launch {
                isLoading = true
                errorText = null
                try {
                    val deferred = async { searchUseCase.search(nextQuery) }
                    val repos = deferred.await()
                    results.clear()
                    results.addAll(repos)
                } catch (_: CancellationException) {
                    // Previous search cancellation on new input.
                } catch (t: Throwable) {
                    results.clear()
                    errorText = t.message ?: "Ошибка поиска"
                } finally {
                    isLoading = false
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { newValue ->
                query = newValue
                debouncedSearch(newValue)
            },
            label = { Text("Поиск GitHub-репозиториев") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (isLoading) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                CircularProgressIndicator()
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        if (errorText != null) {
            Text(
                text = errorText ?: "",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }

        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            items(items = results, key = { it.id }) { repo ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                ) {
                    Text(
                        text = repo.full_name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = repo.description ?: "Без описания",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "Язык: ${repo.language ?: "Unknown"}  •  ⭐ ${repo.stargazers_count}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                HorizontalDivider()
            }
        }
    }
}
