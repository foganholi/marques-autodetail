"""Executor das jornadas Espresso. Preserva XMLs JUnit, capturas reais, versão dos fontes e arquivos de cobertura de cada novo ciclo."""

from pathlib import Path
import subprocess, os, json, datetime, shutil, hashlib, argparse, re, sys

ROOT = Path(__file__).resolve().parent
p = argparse.ArgumentParser()
p.add_argument("--ciclo", required=True)
p.add_argument("--online", action="store_true")
p.add_argument("--unitario", action="store_true")
p.add_argument("--classes", default="com.MatheusFoganholi.marquesautodetail.EliteE2ETest")
a = p.parse_args()
if not re.fullmatch("[A-Za-z0-9][A-Za-z0-9_.-]*", a.ciclo):
    raise SystemExit("ID de ciclo inválido; não use barras nem espaços.")
dest = ROOT / "evidencias" / a.ciclo
if dest.exists():
    raise SystemExit("Ciclo já existe; informe outro identificador para preservar evidência.")
dest.mkdir(parents=True)
inicio = datetime.datetime.now(datetime.timezone.utc).isoformat()
adb = str(
    Path(os.environ.get("ELITE_ANDROID_SDK", str(Path.home() / "AppData/Local/Android/Sdk")))
    / "platform-tools/adb.exe"
)
subprocess.run(
    [adb, "-s", "emulator-5554", "shell", "rm", "-rf", "/sdcard/elite_e2e_evidencias"],
    capture_output=True,
    timeout=30,
)
ambiente = (
    json.loads((ROOT / "ambiente_ativo.json").read_text(encoding="utf-8"))
    if (ROOT / "ambiente_ativo.json").exists()
    else {}
)
(dest / "ambiente.json").write_text(
    json.dumps(ambiente, ensure_ascii=False, indent=2), encoding="utf-8"
)
files = (
    [
        p
        for d in ["android/app/src", "backend/src/main"]
        for p in (ROOT / d).rglob("*")
        if p.is_file()
    ]
    + list(ROOT.glob("*.py"))
    + list(ROOT.glob("*.java"))
    + [ROOT / "android/app/build.gradle.kts"]
)
(dest / "fontes_sha256.json").write_text(
    json.dumps(
        {str(p.relative_to(ROOT)): hashlib.sha256(p.read_bytes()).hexdigest() for p in files},
        indent=2,
    ),
    encoding="utf-8",
)
# Remove somente as saídas temporárias do Gradle; ciclos antigos em evidencias/ são preservados.
for relativo in [
    "outputs/androidTest-results/connected",
    "reports/androidTests/connected",
    "outputs/code_coverage",
]:
    anterior = (ROOT / "android/app/build" / relativo).resolve()
    anterior.relative_to(ROOT.resolve())
    if anterior.is_dir():
        # O relatório UTP inclui nomes de classe e cenário que ultrapassam 260 caracteres.
        longo = "\\\\?\\" + str(anterior) if os.name == "nt" else str(anterior)
        shutil.rmtree(longo)
env = os.environ.copy()
runtime = Path(env.get("ELITE_RUNTIME_ROOT", str(Path.home() / ".elite-autodetail" / "ambiente")))
env["JAVA_HOME"] = env.get("ELITE_GRADLE_JAVA_HOME", str(runtime / "jbr-25"))
with (dest / "execucao.log").open("w", encoding="utf-8") as out:
    result = subprocess.run(
        [str(ROOT / "android/gradlew.bat")]
        + ([] if a.online else ["--offline"])
        + [
            ":app:connectedDebugAndroidTest",
            "-Pandroid.testInstrumentationRunnerArguments.class=" + a.classes,
            "--console=plain",
        ],
        cwd=ROOT / "android",
        env=env,
        stdout=out,
        stderr=subprocess.STDOUT,
        timeout=2400,
    )
for source, folder in [
    ("outputs/androidTest-results/connected", "junit"),
    ("reports/androidTests/connected", "site"),
    ("outputs/code_coverage", "code_coverage"),
]:
    src = ROOT / "android/app/build" / source
    if src.exists():
        for path in src.rglob("*"):
            if path.is_file():
                out = dest / folder / path.relative_to(src)
                os.makedirs("\\\\?\\" + str(out.parent), exist_ok=True)
                shutil.copy2("\\\\?\\" + str(path), "\\\\?\\" + str(out))
adb = str(
    Path(env.get("ELITE_ANDROID_SDK", str(Path.home() / "AppData/Local/Android/Sdk")))
    / "platform-tools/adb.exe"
)
capture_errors = []
images = []
listing = subprocess.run(
    [adb, "-s", "emulator-5554", "shell", "ls", "/sdcard/elite_e2e_evidencias"],
    capture_output=True,
    text=True,
    timeout=30,
)
if listing.returncode:
    capture_errors.append(listing.stderr.strip())
for i, name in enumerate(listing.stdout.splitlines()):
    if not re.fullmatch("[A-Za-z0-9_.-]+\\.png", name):
        continue
    raw = subprocess.run(
        [adb, "-s", "emulator-5554", "exec-out", "cat", "/sdcard/elite_e2e_evidencias/" + name],
        capture_output=True,
        timeout=30,
    )
    if raw.returncode or not raw.stdout.startswith(b"\x89PNG\r\n\x1a\n"):
        capture_errors.append(name + ": " + raw.stderr.decode(errors="replace"))
        continue
    image_dir = dest / "imagens"
    image_dir.mkdir(exist_ok=True)
    sha = hashlib.sha256(raw.stdout).hexdigest()
    output = image_dir / (name.split("_")[0] + "_" + str(i + 1).zfill(2) + "_" + sha[:8] + ".png")
    output.write_bytes(raw.stdout)
    images.append(
        {
            "arquivo": str(output),
            "original_android": name,
            "sha256": sha,
            "coletado_em": datetime.datetime.now(datetime.timezone.utc).isoformat(),
            "descricao": "Captura autêntica Android do cenário "
            + name.split("_")[0]
            + " na execução registrada; arquivo original "
            + name,
        }
    )
(dest / "capturas.json").write_text(
    json.dumps({"imagens": images, "erros": capture_errors}, ensure_ascii=False, indent=2),
    encoding="utf-8",
)
with (dest / "cobertura.log").open("w", encoding="utf-8") as covout:
    covproc = subprocess.run(
        [os.environ.get("ELITE_PYTHON", sys.executable), str(ROOT / "gerar_cobertura_e2e.py")]
        + (["--android-only"] if a.unitario else [])
        + [str(dest / "jacoco")],
        stdout=covout,
        stderr=subprocess.STDOUT,
        timeout=180,
    )
meta = {
    "pasta": str(dest),
    "junit_dir": str(dest / "junit"),
    "inicio": inicio,
    "fim": datetime.datetime.now(datetime.timezone.utc).isoformat(),
    "exit_code": result.returncode,
    "final": False,
    "escopo": "E2E Android JUnit4 Espresso mais API Spring Boot real e PostgreSQL isolado; proxy real de falha de rede; CT046 cliente concorrente B via API e cliente A via UI",
    "tipos": ["Ponta a ponta"],
    "filtro_classes": a.classes,
    "inicio_cobertura": ambiente.get("inicio_cobertura"),
    "escopo_cobertura_api": ambiente.get("escopo_cobertura"),
    "banco": ambiente.get("banco"),
    "cobertura_exit_code": covproc.returncode,
    "imagens": images,
    "erros_captura": capture_errors,
    "captura_origem": "UiAutomation shell screencap durante cada cenário, preservada fora do pacote para sobreviver ao teardown UTP",
    "apk_sha256": hashlib.sha256(
        (ROOT / "android/app/build/outputs/apk/debug/app-debug.apk").read_bytes()
    ).hexdigest(),
}
if a.unitario:
    meta.update(
        tipos=["Unitário"],
        classificacao="Unitário instrumentado",
        escopo="Contratos de dados e regras locais no Android; sem jornada UI, sem rede e sem banco nesta classe.",
    )
(dest / "ciclo.json").write_text(json.dumps(meta, indent=2, ensure_ascii=False), encoding="utf-8")
cycles = [
    json.loads(p.read_text(encoding="utf-8-sig"))
    for p in (ROOT / "evidencias").glob("*/ciclo.json")
]
(ROOT / "ciclos_e2e.json").write_text(
    json.dumps({"ciclos": cycles}, indent=2, ensure_ascii=False), encoding="utf-8"
)
print(json.dumps(meta, ensure_ascii=False))
raise SystemExit(result.returncode or covproc.returncode)
