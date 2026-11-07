// Android CI — the whole pipeline, and the only definition of it. Ported from GitHub Actions in
// AND-132; the workflow file it replaced was deleted in the same change, and AND-139 took the rest
// of GitHub Actions down with it (secrets, caches, run history, Actions itself).
//
// Some comments below still name GitHub Actions. They are there to explain a decision that only
// makes sense against what the old harness did for free — not to point at anything you can go
// and read.
//
// develop    → build and test, nothing more
// release/*  → build and test, then upload the bundle to Play track alpha (closed testing)
// main       → build and test, then PROMOTE that same alpha artifact to production, then
//              tag + GitHub Release. main uploads nothing; see the note above the promote stage.
// PR         → build and test, then upload the staging APK to Firebase App Distribution for QA,
//              as does any build started with DISTRIBUTE. See the Distribute stage.
//
// Each branch compiles its own flavor and nothing else: develop and release/* build development
// (staging), main builds production. See the "Context" stage.
//
// main never takes a direct commit. The only way in is a merge from a release branch.
// The full workflow is documented in CONTRIBUTING.md.
//
// Runs as a Multibranch Pipeline that discovers develop, release/*, main and pull requests. A
// release branch is built as a branch even while its pull request to main is open. Jenkins itself
// lives at 10.3.0.13:8080 in Docker; every stage below runs on the build node 10.3.0.33, which
// carries the label `android` and holds JDK 17 and the Android SDK at /opt/android-sdk.
//
// One deliberate difference from the harness this replaced: there is no cache-pruning stage. Caches
// were pruned there because the repository shared a 10 GB Actions quota; here GRADLE_USER_HOME is a
// directory in the agent's home on a node with 175 GB free that nothing competes for, so the
// cache simply persists and no job has to reason about which part of it is still alive.

pipeline {

    // The node that builds Android. If a second builder ever joins, give it the same label
    // rather than editing this line.
    agent { label 'android' }

    options {
        timestamps()
        // A push already publishing to Play must NOT be interrupted, and this job is per-branch,
        // so serialising is the safe reading of the workflow's concurrency group: a second push
        // to a release branch waits for the upload in flight instead of racing it.
        disableConcurrentBuilds()
        buildDiscarder(logRotator(numToKeepStr: '30', artifactNumToKeepStr: '10'))
        timeout(time: 90, unit: 'MINUTES')
    }

    // A Multibranch job learns its parameters from the Jenkinsfile, so a branch shows
    // "Build with Parameters" only after it has been built once. That first build reads
    // DISTRIBUTE as null, which the Distribute stage treats as false.
    parameters {
        booleanParam(
            name: 'DISTRIBUTE',
            defaultValue: false,
            description: 'Upload the developmentRelease APK to Firebase App Distribution, group qa. A pull request uploads on every push without it.',
        )
    }

    environment {
        // The workflow pinned temurin 17 and the toolchain is unchanged by this migration.
        // Both 17 and 21 are installed on the node; naming 17 here is what keeps a Jenkins build
        // comparable with the GitHub build of the same commit.
        JAVA_HOME = '/usr/lib/jvm/java-17-openjdk-amd64'
        ANDROID_HOME = '/opt/android-sdk'
        ANDROID_SDK_ROOT = '/opt/android-sdk'
        PATH = "/usr/lib/jvm/java-17-openjdk-amd64/bin:${env.PATH}"

        // GRADLE_USER_HOME is deliberately left at the agent's default (~/.gradle): it is what
        // makes the Gradle cache survive between builds, and that is what took the place of
        // gradle/actions/setup-gradle together with the whole prune-caches job.
        // Where the repository lives now. git follows a moved repository, the REST API does not: a
        // POST to the old path answers 307 and the Release is never created (SG-218).
        REPO_SLUG = 'akhmadqasim/core-android'
    }

    stages {

        // Which flavor this branch is, whether this is a pull request, and whether the commit is
        // one the pipeline wrote itself.
        //
        // `develop` is the trunk everyone tests against staging, `main` is what ships. Deriving
        // the flavor here is what stops `develop` from compiling production and `main` from
        // compiling a staging build nobody will ever install.
        //
        // On a branch build BRANCH_NAME is the branch. On a pull request BRANCH_NAME is `PR-123`,
        // so the branch that matters is the TARGET, CHANGE_TARGET — null on a branch build, which
        // is why the fallback order is CHANGE_TARGET first. Anything that is not main builds
        // development, so a release branch, a manual build or a new long-lived branch gets the
        // staging flavor rather than an unresolvable task name. A release branch still uploads
        // production to Play: the publish stage builds that bundle on its own.
        stage('Context') {
            steps {
                script {
                    env.IS_PR = (env.CHANGE_ID != null).toString()
                    env.TARGET_BRANCH = env.CHANGE_TARGET ?: env.BRANCH_NAME

                    if (env.TARGET_BRANCH == 'main') {
                        env.FLAVOR = 'production'
                        env.FLAVOR_TASK = 'Production'
                    } else {
                        env.FLAVOR = 'development'
                        env.FLAVOR_TASK = 'Development'
                    }

                    sh 'chmod +x gradlew'

                    // The record-build stage pushes BUILD_HISTORY.md back to the release branch it
                    // built, or to develop for a build of main. GitHub
                    // silenced the resulting webhook, because a push made with GITHUB_TOKEN does
                    // not start a workflow; Jenkins has no such rule and would build its own
                    // commit forever. The `[skip ci]` marker that commit already carries is the
                    // loop guard, and this is where it is read. Every real stage hangs off the
                    // `Pipeline` stage below, so one `when` switches all of them off at once.
                    //
                    // The SUBJECT only (`%s`), not the whole message (`%B`). recordBuild puts the
                    // marker in the subject, and reading the body as well means any commit that
                    // merely writes about `[skip ci]` — this file's own commit did — skips itself.
                    def subject = sh(returnStdout: true, script: 'git log -1 --pretty=%s').trim()
                    env.CI_SKIP = subject.contains('[skip ci]').toString()

                    if (env.CI_SKIP == 'true') {
                        currentBuild.result = 'NOT_BUILT'
                        currentBuild.description = 'Skipped — [skip ci]'
                        echo 'Head commit carries [skip ci]; this is the build-history commit the pipeline wrote itself. Nothing to do.'
                    } else {
                        currentBuild.description = env.IS_PR == 'true' ?
                            "${env.FLAVOR} · PR → ${env.TARGET_BRANCH}" :
                            "${env.FLAVOR} · ${env.BRANCH_NAME}"
                        echo "Branch \"${env.TARGET_BRANCH}\" builds the ${env.FLAVOR} flavor."
                    }
                }
            }

            post { failure { noteFailedStage() } }
        }

        stage('Pipeline') {

            when { expression { env.CI_SKIP != 'true' } }

            stages {

                // The report task depends on the unit-test tasks, so the tests still run here —
                // one Gradle invocation, no second stage. Its variant is fixed in build-logic
                // (Kover.kt) and does NOT follow the branch: coverage is a report, and one
                // measured variant keeps the numbers comparable between branches. On main the
                // stage below covers the flavor that branch actually ships.
                //
                // A failing test fails this stage, and so the build. The JUnit XML is published in
                // post{} either way, so a red build names the test that broke it — something the
                // GitHub run could only show by reading the log.
                stage('Unit tests and coverage') {
                    steps {
                        sh './gradlew :koverXmlReportCoverage'
                    }

                    post { failure { noteFailedStage() } }
                }

                // Kover measures developmentDebug, so the auth tests that branch on IS_DEVELOPMENT
                // are only ever executed for the development flavor by the stage above. On main
                // that is the wrong half: the flavor being shipped is production, and its branch
                // of those tests would otherwise never run in CI at all.
                stage('Production-flavor unit tests') {
                    when { expression { env.FLAVOR == 'production' } }
                    steps {
                        sh './gradlew testProductionDebugUnitTest'
                    }

                    post { failure { noteFailedStage() } }
                }

                // Both tasks, deliberately. `lint<Flavor>Debug` exists ONLY in the three modules
                // that carry the environment dimension (:app, :core:network, :feature:auth), so
                // running it alone would quietly stop linting the other 18. `lint` covers every
                // module at its default variant; `lint<Flavor>Debug` covers the branch's flavor in
                // the three that have one. On develop the two resolve to the same work and Gradle
                // does it once; on main those three are linted twice, which costs a little time
                // and misses nothing.
                stage('Lint') {
                    steps {
                        sh "./gradlew lint lint${env.FLAVOR_TASK}Debug"
                    }

                    post { failure { noteFailedStage() } }
                }

                // Root-level, not :app-only, so the two flavored libraries are assembled as well.
                // The 18 flavor-less modules have no such task and are compiled anyway, as :app's
                // dependencies.
                stage('Assemble debug APK') {
                    steps {
                        sh "./gradlew assemble${env.FLAVOR_TASK}Debug"
                    }

                    post { failure { noteFailedStage() } }
                }

                // The variant that actually ships, compiled on every push and pull request rather
                // than only inside the publish stage — R8 and resource shrinking break builds that
                // assemble cleanly in debug, and finding that out during a release is finding out
                // too late.
                //
                // No keystore is needed: :app attaches a signingConfig only when KEYSTORE_FILE and
                // friends are set, so this produces an unsigned artifact instead of failing. It
                // does run R8, so it is the slowest stage in the build.
                stage('Assemble release APK') {
                    steps {
                        sh "./gradlew assemble${env.FLAVOR_TASK}Release"
                    }

                    post { failure { noteFailedStage() } }
                }

                // Pull requests only, to develop and to main alike.
                //
                // A pull request carries no versionCode: Play picks one at upload (resolutionStrategy
                // AUTO in app/build.gradle.kts). What it must carry is its CHANGELOG line, at least
                // one line in the top block that the target branch does not have yet.
                // printChangelogSection fails with where to write it, and the same task later fills
                // the App Tester notes and the GitHub Release, so passing here also proves the notes
                // can be read.
                //
                // A back-merge from main brings notes develop already has, so it is not asked for one.
                // When main and develop conflict (both take BUILD_HISTORY.md rows), the back-merge is
                // a backmerge/x.y.z branch cut from main with develop merged in, exempt the same way.
                stage('CHANGELOG must have a new line') {

                    when {
                        allOf {
                            expression { env.IS_PR == 'true' }
                            expression { env.CHANGE_BRANCH != 'main' }
                            expression { !(env.CHANGE_BRANCH ?: '').startsWith('backmerge/') }
                        }
                    }

                    steps {
                        withCredentials([usernamePassword(
                            credentialsId: 'github-token',
                            usernameVariable: 'GH_USER',
                            passwordVariable: 'GH_TOKEN',
                        )]) {
                            sh '''#!/usr/bin/env bash
set -euo pipefail

# The checkout carried its credentials in GIT_ASKPASS, and that is gone by the time this
# step runs: against a private repository a bare `git fetch origin` asks for a username on
# a terminal that does not exist, and dies with "could not read Username". The token is
# handed over explicitly, and the refspec is written out because `git fetch <url> <branch>`
# updates FETCH_HEAD and nothing else — the comparison below reads origin/<target>.
REMOTE="https://${GH_USER}:${GH_TOKEN}@github.com/${REPO_SLUG}.git"
git fetch --no-tags "$REMOTE" "+$CHANGE_TARGET:refs/remotes/origin/$CHANGE_TARGET"

# Kept for the Distribute stage too, which shows QA only the lines this pull request adds.
git show "origin/$CHANGE_TARGET:CHANGELOG" > .changelog-base 2>/dev/null || : > .changelog-base

# Every version with a tag (vX.Y.Z or vX.Y.Z-N), so that a line written under a
# block already released fails here instead of reaching no release notes at all.
RELEASED="$(git ls-remote --tags --refs "$REMOTE" 'v*' \\
  | sed -nE 's#.*refs/tags/v([0-9]+\\.[0-9]+\\.[0-9]+).*#\\1#p' | sort -u | paste -sd, -)"

./gradlew -q printChangelogSection -PchangelogBase=.changelog-base -PchangelogReleased="$RELEASED"
'''
                        }
                    }

                    post { failure { noteFailedStage() } }
                }

                // The build QA tests before a pull request is merged (SG-A-7, Waiting for Test).
                // Play alpha only ever sees a build after the merge, and it carries production,
                // so the staging flavor reaches QA through App Distribution instead. It is the
                // DEVELOPMENT flavor whatever the target branch is: com.simsdig.app.dev is the
                // app that talks to staging, and one flavor per channel keeps App Tester and
                // Play from ever offering the same app.
                //
                // Signed with the release keystore so every distributed build carries the same
                // certificate and installs over the previous one. Without it Gradle would produce
                // an unsigned APK that no phone can install. On a pull request into develop the
                // release APK stage above already built this variant, but
                // assembleDevelopmentRelease here runs R8 again: the
                // Crashlytics plugin stamps every build with a fresh mapping id, and turning the
                // mapping upload on means configuring afresh (SG-316).
                //
                // A branch build uploads only when started with DISTRIBUTE, through "Build with
                // Parameters". A release branch is started with it, because QA runs the full
                // regression on its development build before the short smoke test of alpha
                // (SG-A-14 section 4). A failed upload here then stops the alpha upload too, until
                // the re-run. main never uploads, not even with the parameter: it promotes to
                // production in the stages below, and a failed Firebase upload would skip that.
                stage('Distribute to Firebase App Distribution') {

                    when {
                        anyOf {
                            expression { env.IS_PR == 'true' }
                            allOf {
                                expression { params.DISTRIBUTE == true }
                                not { branch 'main' }
                            }
                        }
                    }

                    steps {
                        script {
                            // Built in Groovy and handed over through the environment, never
                            // pasted into the shell script: the PR title is free text anyone with
                            // a pull request can write, and a backtick in it must stay a backtick.
                            def changes = changelogLines()
                            def notes = distributionNotes(changes)
                            echo "Release notes:\n${notes}"
                            env.DISTRIBUTION_CHANGES = changes

                            // Read before the upload, in the same environment as the stages
                            // above, so it reuses their configuration cache. Assigned only after
                            // the upload succeeded, so a failed upload never claims a version.
                            def version = describeVersion('', '-dev')

                            withCredentials([
                                file(credentialsId: 'android-release-keystore', variable: 'KEYSTORE_FILE'),
                                string(credentialsId: 'android-keystore-password', variable: 'KEYSTORE_PASSWORD'),
                                string(credentialsId: 'android-key-alias', variable: 'KEY_ALIAS'),
                                string(credentialsId: 'android-key-password', variable: 'KEY_PASSWORD'),
                                // A file credential: Gradle receives the PATH of a temporary copy
                                // of the key, so the key itself is never in a variable that a
                                // failing task could print. The copy is deleted when this block
                                // ends.
                                file(credentialsId: 'firebase-app-distribution-json', variable: 'FIREBASE_APP_DISTRIBUTION_CREDENTIALS'),
                            ]) {
                                // This APK reaches QA, so its R8 mapping goes to Crashlytics
                                // (SG-316). The gate stages above leave the upload off.
                                withEnv(["FIREBASE_RELEASE_NOTES=${notes}", 'CRASHLYTICS_UPLOAD_MAPPING=true']) {
                                    // app/build.gradle.kts makes the upload depend on the
                                    // assemble, so the APK sent is always this build's.
                                    //
                                    // The output is also kept in a file, because the link QA opens
                                    // exists only there (SG-117). It is the same text the build
                                    // log shows, so the file exposes nothing new, and cleanWs()
                                    // deletes it with the workspace. requireShipped() reads it
                                    // too, to learn which task failed.
                                    def status = sh(returnStatus: true, script: '''#!/usr/bin/env bash
set -euo pipefail
./gradlew --continue appDistributionUploadDevelopmentRelease 2>&1 \\
  | tee .appdistribution-upload.log
''')
                                    requireShipped(status, '.appdistribution-upload.log')
                                }
                            }
                            env.DISTRIBUTED_VERSION = version
                            env.DISTRIBUTED = "${distributionSubject()} - ${version}"
                            env.DISTRIBUTED_LINK = testerLink('.appdistribution-upload.log')
                        }
                    }

                    post { failure { noteFailedStage() } }
                }

                // ---------------------------------------------------------------------------
                // Everything below publishes, so none of it runs on a pull request.
                //
                // "Production" in the task names is the FLAVOR name, not a Play Store track.
                //
                // The two branches reach Play by different routes, and that is deliberate:
                //
                //   release/*  uploads a new bundle to alpha.
                //   main       uploads nothing. It PROMOTES the artifact alpha already holds.
                //
                // develop uploads nothing. It stays open for other pull requests while a release
                // is tested, and what it gains then must not reach alpha, the track main promotes.
                //
                // main promotes rather than uploads so that what users receive is the exact bundle
                // the testers have been running, not a recompilation nobody has opened. An upload
                // from main would also take a new versionCode, one the testers never saw.
                // ---------------------------------------------------------------------------

                stage('Publish the bundle to Play track alpha') {

                    when {
                        allOf {
                            expression { env.IS_PR != 'true' }
                            branch 'release/*'
                        }
                    }

                    steps {
                        withCredentials([
                            file(credentialsId: 'android-release-keystore', variable: 'KEYSTORE_FILE'),
                            string(credentialsId: 'android-keystore-password', variable: 'KEYSTORE_PASSWORD'),
                            string(credentialsId: 'android-key-alias', variable: 'KEY_ALIAS'),
                            string(credentialsId: 'android-key-password', variable: 'KEY_PASSWORD'),
                            file(credentialsId: 'play-service-account-json', variable: 'PLAY_JSON'),
                        ]) {
                            // Gradle Play Publisher reads the service account from the
                            // environment, and the environment is assembled inside the shell — so
                            // the key never passes through a Groovy variable and never reaches the
                            // build log.
                            //
                            // The output is kept in a file only so requireShipped() can learn which
                            // task failed; cleanWs() deletes it with the workspace.
                            script {
                                def status = sh(returnStatus: true, script: '''#!/usr/bin/env bash
set -euo pipefail
export ANDROID_PUBLISHER_CREDENTIALS="$(cat "$PLAY_JSON")"
# Also what turns on resolutionStrategy AUTO, so Play picks the versionCode of this upload.
export PLAY_TRACK=alpha
# The bundle main later promotes is this one, so its mapping is the one Crashlytics needs (SG-316).
export CRASHLYTICS_UPLOAD_MAPPING=true
./gradlew --continue publishProductionReleaseBundle 2>&1 | tee .play-publish.log
''')
                                requireShipped(status, '.play-publish.log')
                                notePlayed(uploadedVersionCode(), 'alpha')

                                // The upload cannot name its release after a code it learns only
                                // while running, so the same release is renamed in place. A failure
                                // here leaves the build on Play under its versionName alone, which
                                // is no reason to skip the history and the notification.
                                withEnv(["PLAY_RELEASE_NAME=${env.PLAY_VERSION_NAME} (${env.PLAY_VERSION_CODE})"]) {
                                    def renamed = sh(returnStatus: true, script: '''#!/usr/bin/env bash
set -euo pipefail
export ANDROID_PUBLISHER_CREDENTIALS="$(cat "$PLAY_JSON")"
./gradlew promoteProductionReleaseArtifact --update alpha --release-name "$PLAY_RELEASE_NAME"
''')
                                    if (renamed != 0) {
                                        unstable("Uploaded as ${env.PLAY_VERSION_CODE}, but the release could not be named \"${env.PLAY_RELEASE_NAME}\" in Play Console.")
                                    }
                                }
                            }
                        }
                    }

                    post { failure { noteFailedStage() } }
                }

                stage('Promote the alpha artifact to production') {

                    when {
                        allOf {
                            expression { env.IS_PR != 'true' }
                            branch 'main'
                        }
                    }

                    steps {
                        withCredentials([
                            file(credentialsId: 'android-release-keystore', variable: 'KEYSTORE_FILE'),
                            string(credentialsId: 'android-keystore-password', variable: 'KEYSTORE_PASSWORD'),
                            string(credentialsId: 'android-key-alias', variable: 'KEY_ALIAS'),
                            string(credentialsId: 'android-key-password', variable: 'KEY_PASSWORD'),
                            file(credentialsId: 'play-service-account-json', variable: 'PLAY_JSON'),
                        ]) {
                            // main builds the bundle and then throws it away. The build earns its
                            // place for one reason: the R8 mapping.txt archived in post{}. The
                            // release branch arrives with a merge commit, so main holds the same
                            // tree and the same pinned toolchain the last alpha upload compiled,
                            // and the mapping matches the artifact actually being promoted.
                            //
                            // Promote, do not upload.
                            //
                            // promoteProductionReleaseArtifact, NOT the flagless promoteArtifact:
                            // the latter is documented as "Promotes a release for all variants",
                            // which would drag the DevelopmentRelease variant along, and
                            // com.simsdig.app.dev does not exist on Play.
                            //
                            // --release-status completed, not a staged rollout. Play Console:
                            // "Staged rollouts can only be used for app updates, not when
                            // publishing an app for the first time", and the production track has
                            // never held a release. Once one is live, this becomes
                            //
                            //     --release-status inProgress --user-fraction 0.2
                            //
                            // and the remainder is raised by hand in Play Console (20% → 50% → 100%).
                            //
                            // The artifact promoted is whatever alpha holds LAST, which is the last
                            // push to the release branch. Only one release branch may be open at a
                            // time, or the other one's upload is what reaches users while the tag
                            // and CHANGELOG describe this one.
                            //
                            // No --release-name: production keeps the name the alpha upload gave
                            // the release, which already carries its versionCode.
                            script {
                                sh '''#!/usr/bin/env bash
set -euo pipefail

./gradlew bundleProductionRelease

export ANDROID_PUBLISHER_CREDENTIALS="$(cat "$PLAY_JSON")"
./gradlew promoteProductionReleaseArtifact \\
  --from-track alpha \\
  --promote-track production \\
  --release-status completed 2>&1 | tee .play-promote.log
'''
                                notePlayed(promotedVersionCode('.play-promote.log'), 'production')
                            }
                        }
                    }

                    post { failure { noteFailedStage() } }
                }

                // A release branch records its alpha uploads on itself, so the rows reach develop
                // with the back-merge and main with the release merge. main never takes a direct
                // commit, so its production row is written on develop. Both then add rows at the
                // top of the same table, and `merge=union` in .gitattributes keeps the back-merge
                // from conflicting on it.
                //
                // The track recorded here has to be the track the artifact actually landed on,
                // which for main is where it was promoted to — not where it was uploaded. The
                // history is read later to answer "which build went where", and a wrong row is
                // worse than a missing one.
                stage('Record build history') {

                    // Only the branches that publish write history. develop or a feature branch
                    // builds for its own sake — it has sent nothing to Play, so it has nothing to
                    // record, and a history commit from it would be one nobody asked for.
                    when {
                        allOf {
                            expression { env.IS_PR != 'true' }
                            anyOf {
                                branch 'release/*'
                                branch 'main'
                            }
                        }
                    }

                    steps {
                        withCredentials([usernamePassword(
                            credentialsId: 'github-token',
                            usernameVariable: 'GH_USER',
                            passwordVariable: 'GH_TOKEN',
                        )]) {
                            sh '''#!/usr/bin/env bash
set -euo pipefail

TRACK=alpha
TARGET="$BRANCH_NAME"
if [ "$BRANCH_NAME" = "main" ]; then
  TRACK=production
  TARGET=develop
fi

# Through the tokenised remote, not a bare `origin`: the checkout's credentials lived in
# GIT_ASKPASS and are gone by now, so against a private repository a bare fetch asks for a
# username on a terminal that does not exist. The refspec is written out because
# `git fetch <url> <branch>` updates FETCH_HEAD and leaves origin/<branch> untouched — and
# origin/<branch> is exactly what the next line checks out.
REMOTE="https://${GH_USER}:${GH_TOKEN}@github.com/${REPO_SLUG}.git"
git fetch --no-tags "$REMOTE" "+$TARGET:refs/remotes/origin/$TARGET"
git checkout -B ci-history "origin/$TARGET"

# The version the publish stage read off Play and off the commit it built, not off the branch
# checked out above.
./gradlew recordBuild \\
  -Ptrack="$TRACK" \\
  -Pvariant=productionRelease \\
  -PplayVersionName="$PLAY_VERSION_NAME" \\
  -PplayVersionCode="$PLAY_VERSION_CODE" \\
  -Pcommit="$GIT_COMMIT" \\
  -PbuildSource="Jenkins #$BUILD_NUMBER"

if git diff --quiet -- BUILD_HISTORY.md; then
  echo "No history change."
  exit 0
fi

git config user.name  "jenkins[bot]"
git config user.email "jenkins@sman1samarinda.sch.id"
git add BUILD_HISTORY.md
git commit -m "chore(build): record build ${PLAY_VERSION_NAME} ${PLAY_VERSION_CODE} in the history [skip ci]"

# The [skip ci] marker in that subject is what the Context stage reads to stop this push
# from starting another build. Rebase once in case another push got in first.
git push "$REMOTE" "HEAD:$TARGET" || {
  git pull --rebase "$REMOTE" "$TARGET"
  git push "$REMOTE" "HEAD:$TARGET"
}
'''
                        }
                    }

                    post { failure { noteFailedStage() } }
                }

                // Re-running a build is normal. An overwritten tag would make the release history
                // lie, so this stage stops successfully when the tag already exists.
                //
                // The R8 mapping.txt had never been archived anywhere before this migration.
                // Without it, crash stack traces from an older version can no longer be read, so
                // it is attached to the Release when the build produced one. A missing mapping is
                // tolerated and said out loud: a promotion that already reached users must not be
                // undone by an archiving problem.
                stage('Tag and GitHub Release') {

                    when {
                        allOf {
                            expression { env.IS_PR != 'true' }
                            branch 'main'
                        }
                    }

                    steps {
                        withCredentials([usernamePassword(
                            credentialsId: 'github-token',
                            usernameVariable: 'GH_USER',
                            passwordVariable: 'GH_TOKEN',
                        )]) {
                            sh '''#!/usr/bin/env bash
set -euo pipefail

# The record-build stage left the workspace on develop; the notes have to be read from the
# commit that is being released.
git checkout --detach "$GIT_COMMIT"

# The code is the one Play holds on production, so the tag names the build users received
# (SG-A-14 section 6).
NAME="$PLAY_VERSION_NAME"
CODE="$PLAY_VERSION_CODE"
TAG="v$NAME-$CODE"

# Same reason as the fetch in the stage above: `origin` alone has no credentials here.
REMOTE="https://${GH_USER}:${GH_TOKEN}@github.com/${REPO_SLUG}.git"
git fetch --tags --quiet "$REMOTE"
# Any tag of this version, not only this code: a re-run after alpha moved on would otherwise
# promote a newer code and tag the same release a second time.
EXISTING="$(git tag -l "v$NAME" "v$NAME-*" | head -n 1)"
if [ -n "$EXISTING" ]; then
  echo "Release $NAME is already tagged as $EXISTING, nothing to do."
  exit 0
fi

./gradlew -q printChangelogSection -PchangelogVersion="$NAME" > release-notes.md

git config user.name  "jenkins[bot]"
git config user.email "jenkins@sman1samarinda.sch.id"
git tag -a "$TAG" -m "SIMSDIG Android $NAME (versionCode $CODE)"

git push "$REMOTE" "$TAG"

# gh is not installed on the build node and the REST API needs no extra package, so the
# Release is created with curl and jq.
BODY="$(jq -Rs . < release-notes.md)"
RESPONSE="$(curl -sS -X POST \\
  -H "Authorization: Bearer $GH_TOKEN" \\
  -H "Accept: application/vnd.github+json" \\
  "https://api.github.com/repos/${REPO_SLUG}/releases" \\
  -d "{\\"tag_name\\":\\"$TAG\\",\\"name\\":\\"v$NAME ($CODE)\\",\\"body\\":$BODY}")"
RELEASE_ID="$(jq -r '.id // empty' <<< "$RESPONSE")"

if [ -z "$RELEASE_ID" ]; then
  echo "ERROR: the GitHub Release was not created. The tag $TAG is already pushed, so create the Release by hand."
  # The answer says why (a moved repository, a missing permission, a duplicate tag); without it
  # the log only says that it failed.
  echo "GitHub answered: $RESPONSE"
  exit 1
fi

MAPPING="app/build/outputs/mapping/productionRelease/mapping.txt"
if [ -f "$MAPPING" ]; then
  curl -sS -X POST \\
    -H "Authorization: Bearer $GH_TOKEN" \\
    -H "Content-Type: text/plain" \\
    --data-binary "@$MAPPING" \\
    "https://uploads.github.com/repos/${REPO_SLUG}/releases/${RELEASE_ID}/assets?name=mapping-${TAG}.txt" \\
    > /dev/null
  echo "mapping.txt attached to $TAG."
else
  echo "WARNING: mapping.txt not found, so the Release was created without an attachment."
fi
'''
                        }
                    }

                    post { failure { noteFailedStage() } }
                }
            }
        }
    }

    post {

        always {
            script {
                if (env.CI_SKIP == 'true') {
                    return
                }

                // Reporting only, never a gate — which is why each of these is allowed to fail on
                // its own. A reporter outage, or a plugin not yet installed, must not turn a green
                // build red or hold up a release that already reached Play.

                // A red build should name the test that broke it. allowEmptyResults, because a
                // build that failed before the test task ran has no XML to publish and that is not
                // a second failure.
                try {
                    junit allowEmptyResults: true, testResults: '**/build/test-results/**/TEST-*.xml'
                } catch (err) {
                    echo "WARNING: could not publish the test results: ${err}"
                }

                // Kover writes the JaCoCo XML schema, so the Coverage plugin reads it unchanged.
                // Both minimums stay unset because the first baseline is ~6% and a threshold
                // picked before one exists only teaches everyone to lower it. The percentage shown
                // is INSTRUCTION coverage, the same counter the GitHub comment reported; Kover's
                // own HTML counts LINES and reads higher (4.67% vs 5.64% at versionCode 141).
                try {
                    recordCoverage(
                        tools: [[parser: 'JACOCO', pattern: 'build/reports/kover/reportCoverage.xml']],
                        sourceCodeRetention: 'LAST_BUILD',
                    )
                } catch (err) {
                    echo "WARNING: could not publish the coverage report: ${err}"
                }

                // Archived on pull requests only, because that is when someone actually downloads
                // the APK. The flavor follows the target branch, and the name says which one it
                // is: a reviewer on a pull request into main needs the production APK — the one
                // that talks to the live server and offers only the live school — not a staging
                // build wearing the same file name.
                if (env.IS_PR == 'true') {
                    archiveArtifacts(
                        artifacts: "app/build/outputs/apk/${env.FLAVOR}/debug/*.apk",
                        allowEmptyArchive: true,
                        fingerprint: true,
                    )
                }

                // Kept for the same reason the GitHub run kept it: without the mapping, crash
                // stack traces from this version can no longer be read.
                if (env.BRANCH_NAME == 'main' && env.IS_PR != 'true') {
                    archiveArtifacts(
                        artifacts: 'app/build/outputs/mapping/productionRelease/mapping.txt',
                        allowEmptyArchive: true,
                    )
                }

                archiveArtifacts(
                    artifacts: '**/build/reports/lint-results-*.html',
                    allowEmptyArchive: true,
                )

                // The release feed for this app. A red develop or main is something
                // someone has to pick up now, and a green main is what tells the team the
                // Play upload actually happened — neither is visible from Jenkins unless
                // somebody thinks to open it. Last in the block because everything above
                // is a report the message links to, and each of them is allowed to fail
                // on its own before this runs.
                //
                // No CI_SKIP guard needed: the early return at the top of this block
                // already covers the build-history commit, and cleanup{} deletes that
                // build record — announcing a build about to stop existing would leave a
                // message pointing at a 404.
                notifyDiscord('discord-webhook-core-android')

                // The QA channel hears about one thing only: a build it can install (SG-117).
                // Every upload is a new build with a new link, so this sends on every one, and
                // the channel above keeps its quiet-when-green rule.
                if (env.DISTRIBUTED) {
                    notifyDistribution('discord-qa-android-webhook')
                }
            }
        }

        cleanup {
            // The Gradle cache lives in the agent's home, not in the workspace, so wiping the
            // workspace costs nothing but the next checkout — and it is what keeps a stale
            // build/outputs directory from being archived as if this build had produced it.
            cleanWs(deleteDirs: true, notFailBuild: true)

            // NOT_BUILT still leaves a row in the branch's build list, and the only commit that
            // ever reaches it is the build-history commit this pipeline pushed itself — a row
            // nobody will ever open. Dropping the record keeps the branch's build list showing real
            // builds only. The `[skip ci]` guard in the Context stage cannot do this on its own:
            // by the time a Jenkinsfile runs, the build it belongs to already exists.
            //
            // Deleted here in `cleanup`, the last block to run, so every earlier step still saw a
            // build that existed. `rawBuild.delete()` needs a one-time approval under Manage
            // Jenkins → In-process Script Approval; until that is granted the call throws and the
            // build simply stays NOT_BUILT, exactly where it was before. That is what the catch is
            // for — a missing approval must not turn a build red.
            script {
                if (env.CI_SKIP == 'true') {
                    try {
                        currentBuild.rawBuild.delete()
                        echo 'Build record deleted; a [skip ci] commit leaves nothing to show.'
                    } catch (err) {
                        echo "WARNING: could not delete the build record, leaving it NOT_BUILT: ${err}"
                    }
                }
            }
        }
    }
}

// =============================================================================
// Discord
//
// A webhook POST rather than a plugin: this controller has no Discord plugin, and
// neither http_request nor pipeline-utility-steps is installed, so the JSON is built
// here and handed to curl. The webhook URL is a bearer token that happens to be shaped
// like a URL, which is why it lives in a Secret text credential and never in this file.
// =============================================================================

def notifyDiscord(String credentialsId) {
    try {
        def result = currentBuild.currentResult
        def previous = currentBuild.previousBuild?.result

        // Twenty-odd pull-request branches are open at any time and every push to one of
        // them builds. Announcing all of them is how a channel gets muted, and a muted
        // channel cannot report the failure it exists to report. A branch build always
        // sends — develop and main are what the team watches — while a pull request sends
        // only when it breaks, or when it stops being broken. The App Tester link of every
        // upload goes to the QA channel instead, through notifyDistribution.
        if (env.IS_PR == 'true' && result == 'SUCCESS' && previous == 'SUCCESS') {
            echo "[discord] ${env.BRANCH_NAME} was already green; no message sent."
            return
        }

        def colour = [SUCCESS: 3066993, FAILURE: 15158332, UNSTABLE: 15844367,
                      ABORTED: 9807270, NOT_BUILT: 9807270][result] ?: 9807270
        def mark = [SUCCESS: 'OK', FAILURE: 'FAILED', UNSTABLE: 'UNSTABLE',
                    ABORTED: 'ABORTED', NOT_BUILT: 'SKIPPED'][result] ?: result

        // durationString is written for a page that refreshes, so a build still running
        // reads "3 min 43 sec and counting". post{} is not that page.
        def took = discordSafe(currentBuild.durationString?.replace(' and counting', ''))

        // The workspace is still here: cleanWs() runs in cleanup{}, the block after this
        // one. One git call rather than three; %s is the subject line only, so a newline
        // is a separator none of the three values can contain. Guarded on its own so a
        // build that failed before the checkout loses its commit line, not the message.
        def sha = null
        def subject = null
        def author = null
        try {
            def parts = sh(returnStdout: true,
                           script: 'git log -1 --pretty=format:%h%n%s%n%an').trim().readLines()
            sha = parts.size() > 0 ? parts[0] : null
            subject = parts.size() > 1 ? parts[1] : null
            author = parts.size() > 2 ? parts[2] : null
        } catch (err) {
            echo "[discord] no commit metadata in this workspace: ${err}"
        }

        // BRANCH_NAME on a pull request is "PR-123", which says nothing about where the
        // change is going. TARGET_BRANCH is what the Context stage resolved it to.
        def where = env.IS_PR == 'true' ?
            "PR #${env.CHANGE_ID} -> ${discordSafe(env.TARGET_BRANCH)}" :
            discordSafe(env.BRANCH_NAME)

        def fields = []
        fields << '{"name":"Branch","value":' + jsonString(where) + ',"inline":true}'
        fields << '{"name":"Flavor","value":' + jsonString(discordSafe(env.FLAVOR)) + ',"inline":true}'
        fields << '{"name":"Took","value":' + jsonString(took) + ',"inline":true}'
        if (env.FAILED_STAGE) {
            fields << '{"name":"Failed stage","value":' + jsonString(env.FAILED_STAGE) + ',"inline":true}'
        }
        if (env.PUBLISHED) {
            fields << '{"name":"Published","value":' + jsonString(env.PUBLISHED) + ',"inline":true}'
        }
        if (env.DISTRIBUTED) {
            fields << '{"name":"Distributed to App Tester, group qa","value":' + jsonString(env.DISTRIBUTED + '\n' + installLine()) + ',"inline":false}'
        }
        fields << '{"name":"Commit","value":' + jsonString(discordSafe(sha) + ' - ' + clip(discordSafe(subject), 200)) + ',"inline":false}'
        fields << '{"name":"Author","value":' + jsonString(discordSafe(author)) + ',"inline":true}'
        if (env.CHANGE_URL) {
            fields << pullRequestField()
        }

        def payload = '{"username":"Jenkins","embeds":[{' +
            '"title":' + jsonString(clip("${mark} - ${env.JOB_NAME} #${env.BUILD_NUMBER}", 250)) +
            ',"url":' + jsonString(env.BUILD_URL ?: '') +
            ',"color":' + colour +
            ',"fields":[' + fields.join(',') + ']' +
            ',"footer":{"text":' + jsonString('Jenkins - ' + (env.NODE_NAME ?: 'built-in')) + '}' +
            '}]}'

        postDiscord(credentialsId, payload)
        echo "[discord] ${result} announced."
    } catch (err) {
        // Reporting only, never a gate — the same rule the rest of post{} follows. A
        // Discord outage or a mistyped credential ID must not colour the build.
        echo "WARNING: could not send the Discord notification: ${err}"
    }
}

// The message QA acts on: which ticket, which version, and the link that installs it. No
// build status, no duration, nobody mentioned — SG-A-7 keeps tagging QA with the developer,
// who now has a link to send.
def notifyDistribution(String credentialsId) {
    try {
        def fields = []
        fields << '{"name":"Install","value":' + jsonString(installLine()) + ',"inline":false}'
        if (env.CHANGE_URL) {
            fields << pullRequestField()
        }

        // The same heading and "What changed" lines App Tester shows, so the message and the
        // build it links to read alike.
        def payload = '{"username":"Jenkins","embeds":[{' +
            '"title":' + jsonString(clip(distributionHeading(), 250)) +
            ',"url":' + jsonString(env.DISTRIBUTED_LINK ?: (env.BUILD_URL ?: '')) +
            ',"description":' + jsonString(clip("SIMSDIG Dev ${env.DISTRIBUTED_VERSION}\n\n**What changed**\n${discordSafe(env.DISTRIBUTION_CHANGES)}", 4000)) +
            ',"color":3066993' +
            ',"fields":[' + fields.join(',') + ']' +
            ',"footer":{"text":' + jsonString('Firebase App Distribution - group qa') + '}' +
            '}]}'

        postDiscord(credentialsId, payload)
        echo '[discord] distribution announced to QA.'
    } catch (err) {
        echo "WARNING: could not send the QA Discord notification: ${err}"
    }
}

// A masked link to the pull request. The title is free text, and a `[` or `)` in it would end
// Discord's link early, so those are escaped.
def pullRequestField() {
    def title = clip(env.CHANGE_TITLE ?: 'open on GitHub', 120).replaceAll(/([\[\]()])/, '\\\\$1')
    return '{"name":"Pull request","value":' + jsonString('[' + title + '](' + env.CHANGE_URL + ')') + ',"inline":false}'
}

def installLine() {
    return env.DISTRIBUTED_LINK ?
        "[Install from App Tester](${env.DISTRIBUTED_LINK})" :
        'Uploaded, but the App Tester link could not be read. Open App Tester to install.'
}

def postDiscord(String credentialsId, String payload) {
    withCredentials([string(credentialsId: credentialsId, variable: 'DISCORD_WEBHOOK')]) {
        writeFile file: '.discord-payload.json', text: payload, encoding: 'UTF-8'

        // Single quotes on purpose: the secret must be expanded by the shell, not
        // interpolated into the command string by Groovy — the latter is what puts a
        // webhook URL in the build log and trips the "insecure interpolation" warning.
        // `set +x` for the same reason, since Jenkins runs sh with -xe and would
        // otherwise echo the expanded command.
        sh 'set +x; curl -sS -f -X POST -H "Content-Type: application/json" --data-binary @.discord-payload.json "$DISCORD_WEBHOOK" >/dev/null'
    }
}

// Declarative Pipeline keeps no record of which stage failed, so every leaf stage reports
// itself from its own post { failure }. A parent stage's post runs after its children's, so
// the leaf writes first and the parents find the answer already taken.
def noteFailedStage() {
    if (!env.FAILED_STAGE) {
        env.FAILED_STAGE = env.STAGE_NAME
    }
}

// The shipping stages run Gradle with --continue, so a failed Crashlytics mapping upload, which
// only leaves that build's stack traces obfuscated, does not stop the APK or bundle from going
// out (SG-316). That failure alone marks a release branch build UNSTABLE, which Discord reports; on a
// pull request it is only a warning in the log, because GitHub shows UNSTABLE as a red check and
// a red PR cannot merge, while the APK it would block has already reached QA. Any other failed
// task, or a failure Gradle names no task for, fails the stage. The upload cannot be retried later on its own,
// because every build stamps a fresh mapping id: the next shipped build brings a mapping again.
def requireShipped(int status, String logFile) {
    if (status == 0) {
        return
    }
    def failed = sh(returnStdout: true, script: """
        grep -oE "Execution failed for task '[^']+'" '${logFile}' | sort -u || true
    """).trim().readLines()
    if (failed && failed.every { it.contains(':uploadCrashlyticsMappingFile') }) {
        def message = 'Shipped, but Crashlytics did not receive the R8 mapping, so its crashes stay obfuscated.'
        if (env.IS_PR == 'true') {
            echo "WARNING: ${message}"
        } else {
            unstable(message)
        }
        return
    }
    error("Gradle failed with exit code ${status}")
}

// What a release branch or main build put on Play: "Play alpha 2.4.0 (253)", or "Play production
// 2.4.0 (253), tag v2.4.0-253". Called only after the Gradle task succeeded, so a failed upload never
// claims a version. The code is not appVersionCode, because Play picks it at upload. The name is
// read here, before Record build history checks out the branch it commits to.
def notePlayed(String code, String track) {
    env.PLAY_VERSION_CODE = code
    env.PLAY_VERSION_NAME = appVersion()[0]
    env.PUBLISHED = "Play ${track} ${env.PLAY_VERSION_NAME} (${code})" +
        (track == 'production' ? ", tag v${env.PLAY_VERSION_NAME}-${code}" : '')
}

// The code resolutionStrategy AUTO gave the bundle, which Gradle Play Publisher writes before it
// builds and uploads it. Read in the shell like promotedVersionCode: the script-security sandbox
// rejects Groovy's Collection.find(), and that failure turned a successful upload red (SG-371).
def uploadedVersionCode() {
    def file = 'app/build/intermediates/gpp/productionRelease/available-version-codes.txt'
    def code = ''
    withEnv(["CODES_FILE=${file}"]) {
        code = sh(returnStdout: true, script: '''
            [ -f "$CODES_FILE" ] && tr -d '\\r' < "$CODES_FILE" | grep -v '^[[:space:]]*$' | head -n 1 | tr -d ' \\t' | grep -E '^[0-9]+$' || true
        ''').trim()
    }
    if (!code) {
        error("Play holds the build, but its versionCode could not be read from ${file}.")
    }
    return code
}

// A promotion picks no code, so it is read off Gradle Play Publisher's own line in the log,
//
//     Updating [completed] release (com.simsdig.app:[253]) in track 'production'
//
// as the highest code on it, the newest release on the track.
def promotedVersionCode(String logFile) {
    def code = ''
    withEnv(["PLAY_LOG=${logFile}"]) {
        code = sh(returnStdout: true, script: '''
            grep -F "in track 'production'" "$PLAY_LOG" | tail -n 1 \\
              | sed -nE 's/.*:\\[([0-9, ]+)\\]\\).*/\\1/p' | tr ', ' '\\n\\n' \\
              | grep -E '^[0-9]+$' | sort -n | tail -n 1 || true
        ''').trim()
    }
    if (!code) {
        error("Production holds the build, but its versionCode could not be read: no \"in track 'production'\" line in ${logFile}.")
    }
    return code
}

// [versionName, versionCode] from printAppVersion, the defaultConfig version.
def appVersion() {
    return sh(returnStdout: true, script: './gradlew -q printAppVersion | tail -n 1').trim().split(' ')
}

// A flavor's versionNameSuffix is added by the caller: "2.2.2-dev (224)".
def describeVersion(String where, String nameSuffix) {
    def parts = appVersion()
    return parts.size() >= 2 ? "${where}${parts[0]}${nameSuffix} (${parts[1]})" : "${where}${parts.join(' ')}"
}

// The notes App Tester shows above the install button, written for the person about to test
// the build rather than for a developer. On a pull request:
//
//     SG-117 Post the App Tester link to Discord
//
//     What changed
//     - SG-117 Every staging build sent to Firebase App Tester is announced ...
//
//     Server: staging (STAGING - SMAN 1 Samarinda)
//     Commit 1a2b3c4, PR #195 into develop
//     https://github.com/akhmadqasim/core-android/pull/195
//
// The ticket comes first because it is what QA searches by. The PR title loses its
// `type(scope): ` prefix and its `#SG-xxx`, which say nothing to a tester. "What changed" is the
// lines the pull request adds to the top CHANGELOG block, the same outcome-first lines the GitHub
// Release is made of (SG-117). A manual build has no PR, so its heading is the branch and its
// last line the commit alone.
def distributionNotes(String changes) {
    def sha = sh(returnStdout: true, script: 'git rev-parse --short HEAD').trim()
    def lines = [distributionHeading(), '', 'What changed', changes, '',
                 'Server: staging (STAGING - SMAN 1 Samarinda)']
    if (env.IS_PR == 'true') {
        lines << "Commit ${sha}, PR #${env.CHANGE_ID} into ${env.TARGET_BRANCH}"
        lines << env.CHANGE_URL
    } else {
        lines << "Commit ${sha} on ${env.BRANCH_NAME}"
    }
    return lines.join('\n')
}

// "SG-117 Post the App Tester link to Discord" on a pull request, "Branch SG-117" otherwise.
def distributionHeading() {
    if (env.IS_PR != 'true') {
        return "Branch ${env.BRANCH_NAME}"
    }
    def title = plainTitle(splitTicket(env.CHANGE_TITLE ?: '', env.CHANGE_BRANCH ?: '')[1])
    return "${distributionSubject()} ${title}".trim()
}

// "ci(build): post the App Tester link" → "Post the App Tester link". A title that does not
// follow SG-A-3 is returned as it is.
@NonCPS
def plainTitle(String title) {
    def text = title.replaceFirst(/^[a-z]+(\([^)]*\))?!?:\s*/, '')
    return text ? text[0].toUpperCase() + text.substring(1) : text
}

// One "- SG-xxx ..." line per ticket: on a pull request the lines it adds to the top CHANGELOG
// block, which the CHANGELOG stage compared against the target, otherwise the whole top block.
// A branch built by hand may not have its line yet, and that must not stop the upload, so the
// notes then say so instead.
def changelogLines() {
    try {
        def base = fileExists('.changelog-base') ? ' -PchangelogBase=.changelog-base' : ''
        def text = sh(returnStdout: true, script: "./gradlew -q printChangelogSection${base}").replace('\r', '').trim()
        return text ?: '- No CHANGELOG lines for this version.'
    } catch (err) {
        echo "WARNING: could not read the CHANGELOG block: ${err}"
        return '- No CHANGELOG block for this version yet.'
    }
}

// The App Tester link of the release just uploaded, which the plugin prints as
//
//     Share this release with testers who have access: https://appdistribution.firebase...
//
// It is the only place the link exists: the upload task writes no output file. Empty when the
// line is missing, because a plugin that rewords its log must not turn a finished upload red;
// the Discord message then says the link could not be read.
def testerLink(String logFile) {
    try {
        return sh(returnStdout: true, script: """
            grep -oE 'Share this release with testers who have access: https://[^[:space:]]+' '${logFile}' \\
              | tail -n 1 | sed 's/.*: //' || true
        """).trim()
    } catch (err) {
        echo "WARNING: could not read the App Tester link: ${err}"
        return ''
    }
}

// What a distributed build is for, in the words QA searches by: the ticket on a pull
// request, or the PR number when there is none, and the branch on a manual build.
def distributionSubject() {
    if (env.IS_PR != 'true') {
        return env.BRANCH_NAME
    }
    return splitTicket(env.CHANGE_TITLE ?: '', env.CHANGE_BRANCH ?: '')[0] ?: "#${env.CHANGE_ID}"
}

// The ticket from the end of the PR title (`... #SG-116`), else from the branch name
// (`SG-116`), else null. A release branch has neither, and the caller falls back to the PR
// number, the way a CHANGELOG line with no ticket does. @NonCPS because a regex Matcher
// cannot be serialised between pipeline steps.
@NonCPS
def splitTicket(String title, String branch) {
    def inTitle = title.trim() =~ /^(.*?)\s*#([A-Z]+-\d+)$/
    if (inTitle.matches()) {
        return [inTitle.group(2), inTitle.group(1)]
    }
    def inBranch = branch =~ /^([A-Z]+-\d+)/
    if (inBranch.find()) {
        return [inBranch.group(1), title.trim()]
    }
    return [null, title.trim()]
}

// Discord rejects an embed field whose value is the empty string, so everything that
// reaches one passes through here first.
def discordSafe(value) {
    def text = value?.toString()?.trim()
    return (text == null || text.isEmpty()) ? '-' : text
}

def clip(value, int limit) {
    def text = value?.toString() ?: ''
    return text.length() > limit ? text.take(limit - 1) + '...' : text
}

// Groovy escapes inside single quotes too, so a lone backslash is written '\\' and the
// two-character JSON escape "\n" is '\\n' — the pair that trips a reader used to Bash.
def jsonString(value) {
    return '"' + (value == null ? '' : value.toString())
        .replace('\\', '\\\\')
        .replace('"', '\\"')
        .replace('\r', '')
        .replace('\n', '\\n')
        .replace('\t', ' ') + '"'
}
