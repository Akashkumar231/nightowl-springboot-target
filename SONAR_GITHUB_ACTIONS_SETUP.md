# SonarQube Cloud + GitHub Actions setup

Repository: https://github.com/Akashkumar231/nightowl-springboot-target (default branch `main`)
SonarQube Cloud organization: `akashkumar231`  |  project key: `akashkumar231_yadav`  |  secret: `SONAR_TOKEN`

## What was found

| Item | Finding |
|---|---|
| Application location | `devtrack/` (the repository root holds only that folder), not the repo root |
| Build tool | Maven, `devtrack/pom.xml` (Spring Boot parent 4.2.1) |
| Java | 17 (`java.version` and compiler `<release>17</release>`) |
| Tests | Surefire (unit, everything except `*IntegrationTest`) and Failsafe (`*IntegrationTest`), both run by `mvn verify` |
| Coverage | JaCoCo 0.8.14 is configured; `mvn verify` writes `devtrack/target/site/jacoco/jacoco.xml` |
| Existing workflow | `devtrack/.github/workflows/build.yml` is a SonarQube template for the same key, but it sits in a subfolder, so **GitHub never runs it**. It also triggers on `master` (the branch is `main`), runs on Windows and has the build step commented out. It was left untouched and is not used. |
| Project key in the code | `devtrack/pom.xml` and `devtrack/sonar-project.properties` say `devtrack-api` and a local server URL. The workflow overrides both on the command line, so no source or POM change was needed. |

## What was added

`.github/workflows/sonarqube.yml` (at the repository root, which is where GitHub looks):

* Triggers: `push` to `main`; `pull_request` types `opened`, `synchronize`, `reopened`.
* `actions/checkout` with `fetch-depth: 0` (full history).
* JDK 17 (Temurin) with Maven dependency caching, then `mvn -B -ntp clean verify` in `devtrack/`.
* `SonarSource/sonarqube-scan-action` with `projectBaseDir: devtrack`, organization `akashkumar231`, project key `akashkumar231_yadav`, host `https://sonarcloud.io`, token from `${{ secrets.SONAR_TOKEN }}`, and the real JaCoCo and test-report paths. No coverage is invented: if JaCoCo produces no report, Sonar shows no coverage.
* Actions are pinned to commit SHAs (checkout v4.3.1, setup-java v4.9.1, cache v4.3.0, sonarqube-scan-action v8.5.1). The setup-java SHA comes from `git ls-remote` on `actions/setup-java` tag `v4.9.1`; the other three SHAs were taken from the template already in the repository.
* No credentials are stored in the file.

## Validation results

| Check | Result |
|---|---|
| YAML syntax | Parsed successfully with PyYAML (`yaml.safe_load`). Triggers, step order and the scan arguments came out as intended. |
| Branch triggers | `main` for push; the three requested pull-request types. |
| Paths | `devtrack/pom.xml`, `devtrack/target/classes`, `target/test-classes`, `target/site/jacoco/jacoco.xml` match the Maven layout and the JaCoCo config in the POM. |
| Action SHAs | The setup-java SHA was read from GitHub. The other three were not re-checked against GitHub. |
| `SONAR_TOKEN` secret | **Not verified.** The `gh` CLI is not installed here, and no authorized API access was available. See below to add it. |
| Build in CI | **Not verified.** I have not seen `mvn clean verify` finish on this machine: the local test JVM hung after Spring context start (a JVM-attach error on this Windows host). The first CI run is the real test. Run `mvn clean verify` in `devtrack/` from a normal terminal beforehand if you can. |
| Workflow run on GitHub | Not run; nothing has been pushed (see approval note). |

If the Maven step fails in CI, the scan step is skipped, which is intended: the scan needs compiled classes.

## Switching from Automatic Analysis to CI-based analysis

I did not change this; it is a setting in SonarQube Cloud, and the dashboard currently shows Automatic Analysis. A project cannot use both, and the CI scan fails with an error saying automatic analysis is enabled until it is turned off.

1. Open the project at https://sonarcloud.io (organization `akashkumar231`, project `akashkumar231_yadav`).
2. Go to **Administration → Analysis Method**.
3. Turn **Automatic Analysis** off.
4. Keep **With GitHub Actions** as the CI method (the workflow here already does this).
5. Check that the project key in SonarQube Cloud is exactly `akashkumar231_yadav` and the organization key is `akashkumar231`.

Automatic Analysis cannot import JaCoCo coverage, which is why CI analysis is needed for coverage.

## Add the `SONAR_TOKEN` secret

1. In SonarQube Cloud: **My Account → Security → Generate Tokens**. Name it, generate, copy it. Do not paste it into any file or chat.
2. In GitHub: **Repository → Settings → Secrets and variables → Actions → New repository secret**.
3. Name: `SONAR_TOKEN`. Value: the token. Save.

Pull requests from forks do not receive repository secrets, so the scan step fails for them. That is normal GitHub behaviour.

## Exactly what you need to do to make the workflow run

The workflow file is created locally but **not committed or pushed** (you asked not to push or merge without approval).

1. Do the SonarQube Cloud steps above (turn off Automatic Analysis) and add the `SONAR_TOKEN` secret.
2. Review `.github/workflows/sonarqube.yml`, then approve a commit and push to `main`. For example:
   `git add .github/workflows/sonarqube.yml SONAR_GITHUB_ACTIONS_SETUP.md`
   `git commit -m "Add SonarQube Cloud GitHub Actions workflow"`
   `git push origin main`
   (A push to `main` also triggers the first run. A pull request would work too.)
3. Open **GitHub → Actions → "SonarQube Cloud"** and watch the run. The workflow appears there once the file is on `main`, or on a pull request branch that contains it.
4. If the Maven step fails, read its log first; fix the build, since the scan depends on it.
5. Optional: delete the unused `devtrack/.github/workflows/build.yml` so there is one source of truth. It is currently staged but uncommitted (`git rm --cached` or just remove it); I did not touch it.
6. Optional: align `sonar.projectKey` in `devtrack/pom.xml` and `devtrack/sonar-project.properties` (`devtrack-api`) with `akashkumar231_yadav`. The workflow does not need this, but the README and local runs still mention the old key. Also, the POM property `sonar.junit.reportsPaths` is not a standard Sonar property name (`sonar.junit.reportPaths` is); it is harmless since Maven's default report folders are picked up anyway.
