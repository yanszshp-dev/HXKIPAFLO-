package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

enum class BuildTarget(val label: String, val workflowName: String) {
    FLUTTER("Flutter APK", "flutter-apk.yml"),
    ANDROID_NATIVE("Android Native APK", "android-native-apk.yml"),
    REACT_NATIVE("React Native APK", "react-native-apk.yml")
}

data class WorkflowRunSummary(
    val id: Long,
    val name: String,
    val status: String,
    val conclusion: String,
    val htmlUrl: String,
    val createdAt: String
)

class GitHubActionsRepository {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    fun generateWorkflowYaml(target: BuildTarget): String = when (target) {
        BuildTarget.FLUTTER -> """
name: Build Flutter APK
on:
  workflow_dispatch:
  push:
    branches: [ main ]

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: 'temurin'
          java-version: '17'
      - uses: subosito/flutter-action@v2
        with:
          channel: 'stable'
      - run: flutter pub get
      - run: flutter build apk --release
      - uses: actions/upload-artifact@v4
        with:
          name: app-release-apk
          path: build/app/outputs/flutter-apk/app-release.apk
        """.trimIndent()

        BuildTarget.ANDROID_NATIVE -> """
name: Build Android Native APK
on:
  workflow_dispatch:
  push:
    branches: [ main ]

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: 'temurin'
          java-version: '17'
      - run: chmod +x gradlew
      - run: ./gradlew assembleDebug
      - uses: actions/upload-artifact@v4
        with:
          name: native-debug-apk
          path: app/build/outputs/apk/debug/app-debug.apk
        """.trimIndent()

        BuildTarget.REACT_NATIVE -> """
name: Build React Native APK
on:
  workflow_dispatch:
  push:
    branches: [ main ]

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-node@v4
        with:
          node-version: '20'
      - uses: actions/setup-java@v4
        with:
          distribution: 'temurin'
          java-version: '17'
      - run: npm install
      - run: cd android && chmod +x gradlew && ./gradlew assembleRelease
      - uses: actions/upload-artifact@v4
        with:
          name: react-native-release-apk
          path: android/app/build/outputs/apk/release/app-release.apk
        """.trimIndent()
    }

    suspend fun triggerWorkflow(cfg: GitHubBuildConfig, target: BuildTarget): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (cfg.owner.isBlank() || cfg.repo.isBlank() || cfg.token.isBlank()) {
                    throw IllegalArgumentException("Lengkapi Owner, Repo, dan GitHub Token (PAT dengan scope actions/workflow).")
                }
                val workflow = cfg.workflowFile.ifBlank { target.workflowName }
                val url = "https://api.github.com/repos/${cfg.owner}/${cfg.repo}/actions/workflows/$workflow/dispatches"
                val payload = JSONObject().apply {
                    put("ref", cfg.branch.ifBlank { "main" })
                }.toString()
                val req = Request.Builder()
                    .url(url)
                    .header("Accept", "application/vnd.github+json")
                    .header("Authorization", "Bearer ${cfg.token}")
                    .header("X-GitHub-Api-Version", "2022-11-28")
                    .post(payload.toRequestBody("application/json".toMediaType()))
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (resp.code in 200..204) {
                        "Build ${target.label} berhasil dikirim ke GitHub Actions (${cfg.owner}/${cfg.repo} @ ${cfg.branch})."
                    } else {
                        val err = resp.body?.string().orEmpty().take(180)
                        throw IllegalStateException("GitHub API ${resp.code}: $err")
                    }
                }
            }
        }

    suspend fun fetchRecentRuns(cfg: GitHubBuildConfig): Result<List<WorkflowRunSummary>> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (cfg.owner.isBlank() || cfg.repo.isBlank()) {
                    throw IllegalArgumentException("Isi Owner dan Repo GitHub terlebih dahulu.")
                }
                val url = "https://api.github.com/repos/${cfg.owner}/${cfg.repo}/actions/runs?per_page=10"
                val builder = Request.Builder()
                    .url(url)
                    .header("Accept", "application/vnd.github+json")
                    .header("X-GitHub-Api-Version", "2022-11-28")
                if (cfg.token.isNotBlank()) {
                    builder.header("Authorization", "Bearer ${cfg.token}")
                }
                client.newCall(builder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("GitHub API ${resp.code}")
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val arr = json.optJSONArray("workflow_runs") ?: return@runCatching emptyList()
                    buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.getJSONObject(i)
                            add(
                                WorkflowRunSummary(
                                    id = obj.optLong("id"),
                                    name = obj.optString("name", "Workflow"),
                                    status = obj.optString("status", "unknown"),
                                    conclusion = obj.optString("conclusion", "-"),
                                    htmlUrl = obj.optString("html_url", ""),
                                    createdAt = obj.optString("created_at", "")
                                )
                            )
                        }
                    }
                }
            }
        }
}
