"""Coleta e analisa os probes JaCoCo da API e do APK, preservando os denominadores e verificando a versão do bytecode."""

from pathlib import Path
import subprocess, os, sys, json, hashlib

ROOT = Path(__file__).resolve().parent
ENV = Path(
    os.environ.get("ELITE_RUNTIME_ROOT", str(Path.home() / ".elite-autodetail" / "ambiente"))
)
JAVA = Path(os.environ.get("ELITE_JAVA_HOME", str(ENV / "jdk17/jdk-17.0.20.1+1"))) / "bin"
CACHE = (
    Path(os.environ.get("GRADLE_USER_HOME", str(Path.home() / ".gradle")))
    / "caches/modules-2/files-2.1"
)


def dependency(group, name, version):
    p = (
        Path(os.environ.get("ELITE_MAVEN_REPO", str(ENV / "m2")))
        / group.replace(".", "/")
        / name
        / version
        / (name + "-" + version + ".jar")
    )
    if p.is_file():
        return p
    candidates = list((CACHE / group / name / version).rglob(name + "-" + version + ".jar"))
    if len(candidates) != 1:
        raise RuntimeError("Dependência ausente ou ambígua: " + group + ":" + name + ":" + version)
    return candidates[0]


def classpath(version):
    asm = "9.7" if version == "0.8.12" else "9.9"
    jars = [dependency("org.jacoco", n, version) for n in ["org.jacoco.core", "org.jacoco.report"]]
    jars += [dependency("org.ow2.asm", n, asm) for n in ["asm", "asm-commons", "asm-tree"]]
    return (os.pathsep.join(map(str, [ROOT, *jars])), jars)


CP12, _ = classpath("0.8.12")
subprocess.run(
    [str(JAVA / "javac.exe"), "-cp", CP12, str(ROOT / "CoberturaE2E.java")], check=True, timeout=30
)


def command(version, *args):
    cp, jars = classpath(version)
    subprocess.run(
        [str(JAVA / "java.exe"), "-cp", cp, "CoberturaE2E", *map(str, args)], check=True, timeout=90
    )
    return jars


def report(version, execution, classes, source, dest, title):
    jars = command(version, "report", execution, classes, source, dest, title)
    (Path(dest) / "versao_analisador.json").write_text(
        json.dumps(
            {
                "jacoco": version,
                "execucao_sha256": hashlib.sha256(Path(execution).read_bytes()).hexdigest(),
                "jars": [
                    {"path": str(p), "sha256": hashlib.sha256(p.read_bytes()).hexdigest()}
                    for p in jars
                ],
            },
            ensure_ascii=False,
            indent=2,
        ),
        encoding="utf-8",
    )


android_classes = (
    ROOT / "android/app/build/intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes"
)
android_sources = ROOT / "android/app/src/main/java"
if sys.argv[1] == "--reset":
    command("0.8.12", "dump", ROOT / "antes_ciclo.exec", "true")
    raise SystemExit(0)
if sys.argv[1] == "--merge-android":
    dest = Path(sys.argv[2])
    dest.mkdir(parents=True, exist_ok=True)
    command("0.8.14", "merge", dest / "android_combinado.exec", *sys.argv[3:])
    report(
        "0.8.14",
        dest / "android_combinado.exec",
        android_classes,
        android_sources,
        dest / "android",
        "Código Kotlin do mesmo APK durante E2E e testes unitários instrumentados; cobertura conjunta",
    )
    raise SystemExit(0)
android_only = sys.argv[1] == "--android-only"
dest = Path(sys.argv[2] if android_only else sys.argv[1])
dest.mkdir(parents=True, exist_ok=True)
if not android_only:
    command("0.8.12", "dump", dest / "backend.exec")
    report(
        "0.8.12",
        dest / "backend.exec",
        ROOT / "backend/target/classes",
        ROOT / "backend/src/main/java",
        dest / "backend",
        "API durante inicialização, fixtures e jornadas E2E",
    )
ec = list((dest.parent / "code_coverage").rglob("*.ec"))
if len(ec) != 1:
    raise RuntimeError(
        "Esperado um único arquivo .ec Android por ciclo; encontrados " + str(len(ec))
    )
report(
    "0.8.14",
    ec[0],
    android_classes,
    android_sources,
    dest / "android",
    "Código Kotlin compilado do APK; execução instrumentada Android",
)
