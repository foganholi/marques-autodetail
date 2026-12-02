"""Comandos de instalação, demonstração local e execução dos testes do Elite AutoDetail."""

from pathlib import Path
import argparse
import datetime as dt
import json
import os
import re
import shutil
import socket
import subprocess
import sys
import time
import urllib.request
import uuid
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parent
LOCAL = ROOT / ".local"
LOCAL.mkdir(exist_ok=True)
CONFIG = LOCAL / "ferramentas.json"


def configuracao():
    """Lê caminhos da máquina, mantidos fora do versionamento."""
    cfg = json.loads(CONFIG.read_text(encoding="utf8")) if CONFIG.exists() else {}
    defaults = {
        "python": sys.executable,
        "java17": os.environ.get("JAVA_HOME", ""),
        "java_gradle": os.environ.get("ELITE_GRADLE_JAVA_HOME", os.environ.get("JAVA_HOME", "")),
        "maven": shutil.which("mvn.cmd") or shutil.which("mvn") or "",
        "sdk": os.environ.get(
            "ANDROID_HOME",
            os.environ.get("ANDROID_SDK_ROOT", str(Path.home() / "AppData/Local/Android/Sdk")),
        ),
        "postgres_bin": str(Path(shutil.which("psql.exe") or shutil.which("psql") or ".").parent),
        "maven_repo": str(Path.home() / ".m2/repository"),
        "runtime": str(Path.home() / ".elite-autodetail/ambiente"),
        "avd": "EliteAutoDetail_API_36_1",
    }
    return {**defaults, **cfg}


def exigir(c, chave, relativo=""):
    """Falha antes da execução quando uma ferramenta obrigatória não existe."""
    p = Path(c[chave]) / relativo
    if not c[chave] or not p.exists():
        raise RuntimeError(
            f'Configure {chave}: python projeto.py configurar --{chave.replace("_", "-")} CAMINHO'
        )
    return p


def configurar_computador(c):
    """Localiza ferramentas do computador atual, sem depender da configuração de outro PC."""
    programas = Path(os.environ.get("ProgramFiles", r"C:\Program Files"))
    locais = Path(os.environ.get("LOCALAPPDATA", str(Path.home() / "AppData/Local")))

    def pastas(padrao):
        return sorted(programas.glob(padrao), reverse=True)

    def versao_java(pasta):
        try:
            release = (pasta / "release").read_text(encoding="utf8")
            return int(re.search(r'JAVA_VERSION="(\d+)', release).group(1))
        except (OSError, AttributeError, ValueError):
            return None

    javas = [
        Path(valor)
        for valor in [c.get("java17"), c.get("java_gradle"), os.environ.get("JAVA_HOME")]
        if valor
    ]
    for padrao in ["Java/*", "Eclipse Adoptium/*", "Microsoft/jdk*", "Amazon Corretto/*"]:
        javas.extend(pastas(padrao))
    javas.extend([programas / "Android/Android Studio/jbr"])
    javas.extend(sorted((locais / "Programs").glob("Android Studio*/jbr")))

    candidatos = {
        "java17": [p for p in javas if versao_java(p) == 17],
        "java_gradle": [
            (
                Path(c["java_gradle"])
                if c.get("java_gradle")
                and (CONFIG.exists() or os.environ.get("ELITE_GRADLE_JAVA_HOME"))
                else programas / "Android/Android Studio/jbr"
            ),
            programas / "Android/Android Studio/jbr",
            *[p for p in javas if (versao_java(p) or 0) >= 17],
        ],
        "maven": [
            Path(v)
            for v in [
                c.get("maven"),
                shutil.which("mvn.cmd"),
                os.environ.get("MAVEN_HOME"),
                os.environ.get("M2_HOME"),
            ]
            if v
        ]
        + pastas("Apache Software Foundation/apache-maven*")
        + pastas("apache-maven*"),
        "sdk": [Path(c["sdk"]), locais / "Android/Sdk"],
        "postgres_bin": [
            Path(v) for v in [c.get("postgres_bin"), shutil.which("psql.exe")] if v and v != "."
        ]
        + pastas("PostgreSQL/*/bin"),
    }
    rotulos = {
        "java17": "pasta do Java 17 (contém bin/java.exe)",
        "java_gradle": "pasta do JDK do Android Studio/Gradle (contém bin/java.exe)",
        "maven": "pasta do Maven ou arquivo bin/mvn.cmd",
        "sdk": "pasta do Android SDK (contém platform-tools/adb.exe)",
        "postgres_bin": "pasta bin do PostgreSQL (contém psql.exe e initdb.exe)",
    }

    def normalizar(chave, valor):
        pasta = Path(os.path.expandvars(str(valor).strip().strip('"'))).expanduser()
        if chave in ("java17", "java_gradle"):
            if pasta.name.lower() == "java.exe":
                pasta = pasta.parent.parent
            if (pasta / "bin/java.exe").is_file() and (pasta / "bin/javac.exe").is_file():
                versao = versao_java(pasta)
                if chave == "java17" and versao != 17:
                    return None
                if chave == "java_gradle" and (versao or 0) < 17:
                    return None
                return pasta
        elif chave == "maven":
            for arquivo in [pasta, pasta / "mvn.cmd", pasta / "bin/mvn.cmd"]:
                if arquivo.is_file() and arquivo.name.lower() == "mvn.cmd":
                    return arquivo
        elif chave == "sdk":
            if (pasta / "platform-tools/adb.exe").is_file() and (
                pasta / "emulator/emulator.exe"
            ).is_file():
                return pasta
        elif chave == "postgres_bin":
            for diretorio in [pasta.parent if pasta.is_file() else pasta, pasta / "bin"]:
                if all(
                    (diretorio / nome).is_file()
                    for nome in ["psql.exe", "initdb.exe", "pg_ctl.exe", "pg_isready.exe"]
                ):
                    return diretorio
        return None

    print("Configurando as ferramentas DESTE computador. Nenhum programa será instalado.")
    for chave, opcoes in candidatos.items():
        escolhido = next((p for v in opcoes if (p := normalizar(chave, v)) is not None), None)
        while escolhido is None:
            print("Não localizado:", rotulos[chave])
            try:
                informado = input("Cole o caminho instalado neste computador: ").strip()
            except EOFError as erro:
                raise RuntimeError(
                    "Execute configurar em um terminal para informar " + rotulos[chave]
                ) from erro
            if not informado:
                raise RuntimeError("Configuração interrompida; informe " + rotulos[chave])
            escolhido = normalizar(chave, informado)
            if escolhido is None:
                print(
                    "Esse caminho não contém a ferramenta ou a versão exigida. Confira e tente novamente."
                )
        c[chave] = str(escolhido.resolve())
        print("OK", chave + ":", c[chave])
    c["python"] = sys.executable
    return c


def ambiente(c, gradle=False):
    """Prepara somente o ambiente do subprocesso, sem alterar variáveis do Windows."""
    env = os.environ.copy()
    env["JAVA_HOME"] = str(
        exigir(c, "java_gradle" if gradle else "java17", "bin/java.exe").parent.parent
    )
    env["PATH"] = str(Path(env["JAVA_HOME"]) / "bin") + os.pathsep + env.get("PATH", "")
    env["ANDROID_HOME"] = c["sdk"]
    env["ANDROID_SDK_ROOT"] = c["sdk"]
    env["MAVEN_OPTS"] = env.get("MAVEN_OPTS", "") + " -Dfile.encoding=UTF-8"
    return env


def comando(cmd, cwd=ROOT, env=None, log=None, timeout=None):
    """Executa o comando real, mostra sua saída e preserva a falha quando ocorrer."""
    print("\n>", " ".join(map(str, cmd)), flush=True)
    if log:
        log.parent.mkdir(parents=True, exist_ok=True)
        with log.open("w", encoding="utf8") as out:
            p = subprocess.Popen(
                list(map(str, cmd)),
                cwd=cwd,
                env=env,
                stdout=subprocess.PIPE,
                stderr=subprocess.STDOUT,
                text=True,
                encoding="utf8",
                errors="replace",
            )
            for line in p.stdout:
                print(line, end="", flush=True)
                out.write(line)
            rc = p.wait(timeout=timeout)
    else:
        rc = subprocess.run(list(map(str, cmd)), cwd=cwd, env=env, timeout=timeout).returncode
    if rc:
        raise RuntimeError(f"Comando terminou com código {rc}. Consulte a saída ou {log}.")


def maven(c, pasta, argumentos, log=None):
    comando(
        [
            exigir(c, "maven"),
            "-B",
            "-ntp",
            f'-Dmaven.repo.local={c["maven_repo"]}',
            *argumentos,
        ],
        ROOT / pasta,
        ambiente(c),
        log,
    )


def sql(c, consulta, banco="postgres"):
    env = os.environ.copy()
    env["PGPASSWORD"] = "elite_aula14_local"
    p = subprocess.run(
        [
            str(exigir(c, "postgres_bin", "psql.exe")),
            "-h",
            "127.0.0.1",
            "-p",
            "55434",
            "-U",
            "elite_test",
            "-d",
            banco,
            "-At",
            "-v",
            "ON_ERROR_STOP=1",
            "-c",
            consulta,
        ],
        capture_output=True,
        text=True,
        env=env,
    )
    if p.returncode:
        raise RuntimeError(p.stderr)
    return p.stdout.strip()


def banco(c):
    """Inicia PostgreSQL local se necessário e cria três bancos separados, sem apagar os existentes."""
    pg = exigir(c, "postgres_bin", "pg_isready.exe").parent
    ready = (
        subprocess.run(
            [str(pg / "pg_isready.exe"), "-h", "127.0.0.1", "-p", "55434"],
            capture_output=True,
        ).returncode
        == 0
    )
    if not ready:
        data = Path(c.get("postgres_data", str(LOCAL / "pgdata")))
        if not (data / "PG_VERSION").exists():
            data.parent.mkdir(parents=True, exist_ok=True)
            comando(
                [
                    pg / "initdb.exe",
                    "-D",
                    data,
                    "-U",
                    "elite_test",
                    "-A",
                    "trust",
                    "--encoding=UTF8",
                    "--locale=C",
                ]
            )
        comando(
            [
                pg / "pg_ctl.exe",
                "-D",
                data,
                "-l",
                LOCAL / "postgres.log",
                "-o",
                "-h 127.0.0.1 -p 55434",
                "-w",
                "start",
            ]
        )
    for name in [
        "elite_apresentacao",
        "elite_integracao_apresentacao",
        "elite_e2e_apresentacao",
    ]:
        if not sql(c, f"SELECT 1 FROM pg_database WHERE datname='{name}'"):
            sql(c, f"CREATE DATABASE {name}")
        print("Banco disponível:", name)


def adb(c, *args, capturar=False):
    cmd = [str(exigir(c, "sdk", "platform-tools/adb.exe")), *args]
    if capturar:
        p = subprocess.run(cmd, capture_output=True, text=True)
        if p.returncode:
            raise RuntimeError(p.stderr)
        return p.stdout.strip()
    comando(cmd)


def emulador(c):
    """Reutiliza o emulador 5554 ou inicia o AVD configurado e aguarda a inicialização."""
    adb(c, "start-server", capturar=True)
    if "emulator-5554\tdevice" not in adb(c, "devices", capturar=True):
        exe = exigir(c, "sdk", "emulator/emulator.exe")
        avds = subprocess.run(
            [str(exe), "-list-avds"], capture_output=True, text=True
        ).stdout.splitlines()
        avd = c["avd"] if c["avd"] in avds else (avds[0] if avds else None)
        if not avd:
            raise RuntimeError(
                "Crie um AVD no Device Manager do Android Studio. Consulte docs/EMULADOR.md."
            )
        subprocess.Popen(
            [str(exe), "-avd", avd, "-port", "5554", "-no-snapshot-load"],
            stdout=(LOCAL / "emulador.log").open("w"),
            stderr=subprocess.STDOUT,
            creationflags=0x08000000,
        )
    for _ in range(180):
        try:
            if (
                adb(
                    c,
                    "-s",
                    "emulator-5554",
                    "shell",
                    "getprop",
                    "sys.boot_completed",
                    capturar=True,
                )
                == "1"
            ):
                print("Emulador pronto.")
                return
        except RuntimeError:
            pass
        time.sleep(1)
    raise RuntimeError("O emulador não terminou de iniciar; abra o Device Manager e confira o AVD.")


def instalar(c, modo):
    """Gera o APK a partir dos fontes e instala sem remover os dados existentes."""
    emulador(c)
    variante = "Demo" if modo == "demo" else "Debug"
    comando(
        [ROOT / "android/gradlew.bat", f":app:assemble{variante}", "--console=plain"],
        ROOT / "android",
        ambiente(c, True),
    )
    apk = ROOT / f"android/app/build/outputs/apk/{variante.lower()}/app-{variante.lower()}.apk"
    adb(c, "-s", "emulator-5554", "install", "-r", str(apk))
    if modo == "demo":
        adb(
            c,
            "-s",
            "emulator-5554",
            "shell",
            "am",
            "start",
            "-n",
            "com.MatheusFoganholi.marquesautodetail.demo/com.MatheusFoganholi.marquesautodetail.ui.LoginActivity",
        )
    print("APK gerado:", apk)


def api(c):
    """Mantém a API da demonstração em primeiro plano; Ctrl+C a encerra."""
    banco(c)
    maven(c, "backend", ["-DskipTests", "package"])
    cmd = [
        str(exigir(c, "java17", "bin/java.exe")),
        "-jar",
        str(ROOT / "backend/target/marques-autodetail-api-0.0.1-SNAPSHOT.jar"),
        "--spring.profiles.active=local",
    ]
    server = subprocess.Popen(cmd, cwd=ROOT, env=ambiente(c))
    try:
        for _ in range(90):
            if server.poll() is not None:
                raise RuntimeError(
                    "A API encerrou durante a inicialização. Confira a mensagem acima."
                )
            try:
                with urllib.request.urlopen(
                    "http://127.0.0.1:18090/api/empresas", timeout=1
                ) as response:
                    if json.load(response):
                        break
            except Exception:
                pass
            time.sleep(1)
        else:
            raise RuntimeError("A API não ficou pronta no prazo esperado.")
        print(
            "\nAPI PRONTA: http://localhost:18090/api\nMantenha este terminal aberto. Ctrl+C encerra a API.",
            flush=True,
        )
        server.wait()
    finally:
        if server.poll() is None:
            server.terminate()
            server.wait(timeout=20)


def preparar(c):
    """Baixa e compila as dependências antes da apresentação, sem executar os testes."""
    for pasta in ["backend", "android/unidade-jvm", "integracao-http/integracao-jvm"]:
        maven(c, pasta, ["-DskipTests", "verify"])
    # A análise do APK usa JaCoCo 0.8.14; a análise da API continua em 0.8.12.
    maven(
        c,
        "backend",
        ["dependency:get", "-Dartifact=org.jacoco:org.jacoco.report:0.8.14"],
    )
    comando(
        [
            ROOT / "android/gradlew.bat",
            ":app:assembleDemo",
            ":app:assembleDebugAndroidTest",
            "--console=plain",
        ],
        ROOT / "android",
        ambiente(c, True),
    )
    print("Dependências preparadas. Execute as suítes para obter resultados reais.")


def resultados_junit(folder):
    """Conta execuções e tempos dos XMLs nativos, sem estimar ou substituir resultados."""
    tests = [t for f in folder.rglob("TEST-*.xml") for t in ET.parse(f).getroot().iter("testcase")]
    failures = sum(t.find("failure") is not None for t in tests)
    errors = sum(t.find("error") is not None for t in tests)
    skipped = sum(t.find("skipped") is not None for t in tests)
    return {
        "executados": len(tests),
        "aprovados": len(tests) - failures - errors - skipped,
        "falhas": failures,
        "erros": errors,
        "ignorados": skipped,
        "tempo_casos_s": round(sum(float(t.get("time", 0)) for t in tests), 6),
    }


def validar_e2e(folder):
    """Conclui o ciclo somente após conferir os XMLs nativos e o bytecode da cobertura."""
    data = resultados_junit(folder / "junit")
    if not data["executados"]:
        raise RuntimeError("A execução não produziu casos JUnit; o ciclo não pode ser concluído.")
    for scope in ["android", "backend"]:
        base = folder / "jacoco" / scope
        ET.parse(base / "jacoco.xml")
        compat = json.loads((base / "compatibilidade_bytecode.json").read_text(encoding="utf8"))
        if compat.get("classes_incompativeis"):
            raise RuntimeError("Bytecode incompatível na cobertura de " + scope)
    metadata = json.loads((folder / "ciclo.json").read_text(encoding="utf8"))
    metadata["final"] = (
        metadata["exit_code"] == 0
        and metadata["cobertura_exit_code"] == 0
        and data["aprovados"] == data["executados"]
    )
    metadata["resultados_junit"] = data
    (folder / "ciclo.json").write_text(
        json.dumps(metadata, ensure_ascii=False, indent=2), encoding="utf8"
    )
    ciclos = [
        json.loads(f.read_text(encoding="utf8")) for f in (ROOT / "evidencias").glob("*/ciclo.json")
    ]
    (ROOT / "ciclos_e2e.json").write_text(
        json.dumps({"ciclos": ciclos}, ensure_ascii=False, indent=2), encoding="utf8"
    )
    return data


def e2e(c, ciclo, amostra, offline=False, classes=None):
    """Executa o Espresso contra a API e o banco reais em um ambiente exclusivo de testes."""
    banco(c)
    emulador(c)
    env = ambiente(c)
    env.update(
        ELITE_RUNTIME_ROOT=c["runtime"],
        ELITE_PG_BIN=c["postgres_bin"],
        ELITE_JAVA_HOME=c["java17"],
        ELITE_GRADLE_JAVA_HOME=c["java_gradle"],
        ELITE_MAVEN_CMD=c["maven"],
        ELITE_MAVEN_REPO=c["maven_repo"],
        ELITE_ANDROID_SDK=c["sdk"],
        ELITE_PYTHON=sys.executable,
        ELITE_E2E_DB="elite_e2e_" + ciclo.replace("-", "_"),
    )
    # Não reaproveita uma API cuja versão e origem não pertencem a esta execução.
    for port in [18080, 18081, 18082, 6301]:
        with socket.socket() as conn:
            conn.settimeout(0.5)
            if conn.connect_ex(("127.0.0.1", port)) == 0:
                raise RuntimeError(
                    f"A porta E2E {port} já está ocupada. Encerre o ambiente anterior antes deste ciclo."
                )
    env["ELITE_OFFLINE"] = "1" if offline else "0"
    with (LOCAL / "e2e-ambiente.log").open("w", encoding="utf8") as log:
        server = subprocess.Popen(
            [sys.executable, str(ROOT / "ambiente_e2e.py")],
            cwd=ROOT,
            env=env,
            stdout=log,
            stderr=subprocess.STDOUT,
            creationflags=0x08000000,
        )
        try:
            for _ in range(180):
                if server.poll() is not None:
                    raise RuntimeError("Ambiente E2E encerrou; consulte .local/e2e-ambiente.log.")
                try:
                    urllib.request.urlopen("http://127.0.0.1:18082/events", timeout=1).close()
                    break
                except Exception:
                    time.sleep(1)
            else:
                raise RuntimeError("Ambiente E2E não iniciou; consulte .local/e2e-ambiente.log.")
            args = ["--ciclo", ciclo] + ([] if offline else ["--online"])
            if classes:
                args += ["--classes", classes]
            elif amostra:
                prefix = "com.MatheusFoganholi.marquesautodetail.EliteE2ETest#"
                args += [
                    "--classes",
                    ",".join(
                        prefix + n
                        for n in [
                            "CT045_jornada_reserva_pendente_no_banco",
                            "CT054_empresa_confirma_conclui_cliente_acompanha",
                            "CT062_avaliacao_cinco_unica_apos_conclusao",
                        ]
                    ),
                ]
            comando([sys.executable, ROOT / "Executar_E2E.py", *args], env=env)
        finally:
            if server.poll() is None:
                subprocess.run(
                    ["taskkill", "/PID", str(server.pid), "/T", "/F"],
                    capture_output=True,
                )
    return ROOT / "evidencias" / ciclo


def conferir_casos_entrega(folder, modulo, amostra=False):
    """Confere os métodos JUnit contra os scripts que acompanharam o relatório entregue."""
    referencia = json.loads((ROOT / "docs/CASOS_ENTREGA.json").read_text(encoding="utf8"))
    previstos = {
        (classe["classe"], metodo)
        for classe in referencia["modulos"][modulo]
        for metodo in classe["metodos"]
    }
    if amostra:
        previstos = {
            item for item in previstos if item[1].startswith(("CT045_", "CT054_", "CT062_"))
        }
    encontrados = [
        (caso.get("classname"), caso.get("name"))
        for xml in folder.rglob("TEST-*.xml")
        for caso in ET.parse(xml).getroot().iter("testcase")
    ]
    if set(encontrados) != previstos or len(encontrados) != len(previstos):
        raise RuntimeError(
            f"Casos diferentes do documento em {modulo}: "
            f"ausentes={sorted(previstos - set(encontrados))}; "
            f"extras={sorted(set(encontrados) - previstos)}; "
            f"execuções={len(encontrados)}, previstos={len(previstos)}."
        )
    print(f"Conferência com a entrega: {modulo}, {len(previstos)} métodos correspondentes.")


def testes(c, tipo, offline=False, amostra=False, suite="entrega"):
    """Cria um ciclo novo e guarda resultados unitários, HTTP e E2E em escopos separados."""
    ciclo = "ciclo-" + dt.datetime.now().strftime("%Y%m%d-%H%M%S") + "-" + uuid.uuid4().hex[:5]
    dest = LOCAL / "resultados" / ciclo
    dest.mkdir(parents=True)
    modules = []
    if tipo in ("unitarios", "todos"):
        modules += [
            (
                "api-unitario",
                "backend",
                "PlanoEquipeHTest,RegressoesEtapa3Test,HorarioLimitesTest,AutorizacaoCriacaoTest",
            ),
            ("kotlin-unitario", "android/unidade-jvm", None),
        ]
    if tipo in ("integracao", "todos"):
        modules += [
            (
                "api-integracao",
                "backend",
                "IntegracaoEquipeHTest,RegressoesIntegracaoEquipeHTest",
            ),
            ("http-integracao", "integracao-http/integracao-jvm", None),
        ]
    if suite == "entrega":
        referencia = json.loads((ROOT / "docs/CASOS_ENTREGA.json").read_text(encoding="utf8"))
        # Seletores explícitos impedem que regressões posteriores mudem o escopo da apresentação.
        modules = [
            (
                nome,
                pasta,
                ",".join(
                    classe["classe"] + "#" + "+".join(classe["metodos"])
                    for classe in referencia["modulos"][nome]
                ),
            )
            for nome, pasta, _ in modules
        ]
    summary = {
        "ciclo": ciclo,
        "tipo": tipo,
        "amostra": amostra,
        "suite": suite,
        "modulos": [],
        "inicio": dt.datetime.now().astimezone().isoformat(),
    }
    ativo = None
    summary["estado"] = "EM_EXECUCAO"
    try:
        if tipo in ("integracao", "todos"):
            banco(c)
        for name, pasta, filtro in modules:
            build = dest / name
            ativo = {"modulo": name, "pasta": str(build)}
            args = (["--offline"] if offline else []) + [
                "clean",
                "verify",
                f"-Delite.build.directory={build}",
            ]
            if filtro:
                args += ["-Dtest=" + filtro]
            env = ambiente(c)
            env["ELITE_TEST_DB_URL"] = (
                "jdbc:postgresql://localhost:55434/elite_integracao_apresentacao"
            )
            if name == "api-integracao":
                comando(
                    [
                        exigir(c, "maven"),
                        "-B",
                        "-ntp",
                        f'-Dmaven.repo.local={c["maven_repo"]}',
                        *args,
                    ],
                    ROOT / pasta,
                    env,
                    dest / f"{name}.log",
                )
            else:
                maven(c, pasta, args, dest / f"{name}.log")
            data = resultados_junit(build / "surefire-reports")
            if not data["executados"]:
                raise RuntimeError("Nenhum teste JUnit foi encontrado em " + str(build))
            if suite == "entrega":
                conferir_casos_entrega(build / "surefire-reports", name)
            summary["modulos"].append({"modulo": name, "pasta": str(build), **data})
            (dest / "resultado.json").write_text(
                json.dumps(summary, ensure_ascii=False, indent=2), encoding="utf8"
            )
        if tipo in ("e2e", "todos"):
            ativo = {"modulo": "e2e", "pasta": str(ROOT / "evidencias" / ciclo)}
            folder = e2e(c, ciclo, amostra, offline)
            summary["modulos"].append(
                {"modulo": "e2e", "pasta": str(folder), **validar_e2e(folder)}
            )
            if suite == "entrega":
                conferir_casos_entrega(folder / "junit", "e2e", amostra)
        summary["estado"] = "CONCLUIDO"
    except (RuntimeError, KeyboardInterrupt) as error:
        summary["estado"] = "FALHOU"
        summary["erro_execucao"] = str(error)
        if ativo and not any(m["modulo"] == ativo["modulo"] for m in summary["modulos"]):
            pasta_xml = Path(ativo["pasta"]) / (
                "junit" if ativo["modulo"] == "e2e" else "surefire-reports"
            )
            summary["modulos"].append({**ativo, **resultados_junit(pasta_xml)})
        raise
    finally:
        summary["fim"] = dt.datetime.now().astimezone().isoformat()
        (dest / "resultado.json").write_text(
            json.dumps(summary, ensure_ascii=False, indent=2), encoding="utf8"
        )
        (LOCAL / "ultimo-ciclo.txt").write_text(str(dest), encoding="utf8")
    print("\nRESULTADOS REAIS DO CICLO\n" + json.dumps(summary, ensure_ascii=False, indent=2))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    subs = parser.add_subparsers(dest="acao", required=True)
    conf = subs.add_parser("configurar", help="Salvar os caminhos das ferramentas desta máquina")
    for field in [
        "python",
        "java17",
        "java_gradle",
        "maven",
        "maven_repo",
        "sdk",
        "postgres_bin",
        "postgres_data",
        "runtime",
        "avd",
    ]:
        conf.add_argument("--" + field.replace("_", "-"))
    for name in ["verificar", "preparar", "banco", "api", "emulador", "lint"]:
        subs.add_parser(name)
    reports = subs.add_parser("relatorios")
    reports.add_argument("--tipo", choices=["unitarios", "integracao", "e2e", "todos"])
    reports.add_argument("--abrir", action="store_true")
    reports.add_argument("--completo", action="store_true")
    reports.add_argument("--suite", choices=["entrega", "revisao"], default="entrega")
    install = subs.add_parser("instalar")
    install.add_argument("--modo", choices=["demo", "e2e"], default="demo")
    test = subs.add_parser("testes")
    test.add_argument("--tipo", choices=["unitarios", "integracao", "e2e", "todos"], required=True)
    test.add_argument("--offline", action="store_true")
    test.add_argument("--amostra", action="store_true")
    test.add_argument("--suite", choices=["entrega", "revisao"], default="entrega")
    args = parser.parse_args()
    c = configuracao()
    if args.acao == "configurar":
        informados = {k: v for k, v in vars(args).items() if k != "acao" and v is not None}
        c.update(informados)
        if not informados:
            c = configurar_computador(c)
        CONFIG.write_text(json.dumps(c, ensure_ascii=False, indent=2), encoding="utf8")
        print("Configuração local salva:", CONFIG)
        if Path(c["sdk"]).is_dir():
            sdk_path = Path(c["sdk"]).as_posix().replace(":", chr(92) + ":")
            (ROOT / "android/local.properties").write_text(
                "sdk.dir=" + sdk_path + "\n", encoding="utf8", newline="\n"
            )
    elif args.acao == "verificar":
        for key, rel in [
            ("java17", "bin/java.exe"),
            ("java_gradle", "bin/java.exe"),
            ("maven", ""),
            ("sdk", "platform-tools/adb.exe"),
            ("postgres_bin", "psql.exe"),
        ]:
            print(key, exigir(c, key, rel))
    elif args.acao == "banco":
        banco(c)
    elif args.acao == "api":
        api(c)
    elif args.acao == "preparar":
        preparar(c)
    elif args.acao == "lint":
        comando(
            [ROOT / "android/gradlew.bat", ":app:lintDemo", "--console=plain"],
            ROOT / "android",
            ambiente(c, True),
        )
    elif args.acao == "emulador":
        emulador(c)
    elif args.acao == "instalar":
        instalar(c, args.modo)
    elif args.acao == "testes":
        testes(c, args.tipo, args.offline, args.amostra, args.suite)
    elif args.acao == "relatorios":
        choices = []
        for f in (LOCAL / "resultados").glob("*/resultado.json"):
            data = json.loads(f.read_text(encoding="utf8"))
            if data.get("suite", "revisao") != args.suite:
                continue
            modulos = {m["modulo"] for m in data["modulos"]}
            tipo = data.get("tipo") or (
                "e2e"
                if "e2e" in modulos
                else "unitarios" if "api-unitario" in modulos else "integracao"
            )
            if args.completo and data.get("amostra"):
                continue
            if args.tipo is None or args.tipo == tipo:
                choices.append(f)
        if not choices:
            raise RuntimeError("Execute os testes deste tipo antes de abrir os relatórios.")
        # A data da execução prevalece sobre edições posteriores dos metadados do ciclo.
        dest = max(
            choices,
            key=lambda f: json.loads(f.read_text(encoding="utf8")).get("inicio", ""),
        ).parent
        print("Ciclo:", dest)
        print("Suíte:", args.suite)
        data = json.loads((dest / "resultado.json").read_text(encoding="utf8"))
        print(
            "Seleção:",
            (
                "amostra de jornadas"
                if data.get("amostra")
                else "ciclo completo do tipo selecionado"
            ),
        )
        for module in data["modulos"]:
            folder = Path(module["pasta"])
            principais = [
                folder / "site/surefire-report.html",
                folder / "site/index.html",
                folder / "site/jacoco/index.html",
                folder / "jacoco/android/index.html",
                folder / "jacoco/backend/index.html",
            ]
            if module["modulo"] == "e2e":
                junit_index = min(
                    (folder / "site").rglob("index.html"),
                    key=lambda f: len(f.parts),
                    default=None,
                )
                if junit_index is not None and junit_index not in principais:
                    principais.insert(0, junit_index)
            for file in [f for f in principais if f.is_file()]:
                print(module["modulo"], file)
                if args.abrir:
                    os.startfile(file)
        print((dest / "resultado.json").read_text(encoding="utf8"))


if __name__ == "__main__":
    try:
        main()
    except (RuntimeError, KeyboardInterrupt) as error:
        print("\nExecução encerrada:", error, file=sys.stderr)
        sys.exit(1)
