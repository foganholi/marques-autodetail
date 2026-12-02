"""Ambiente E2E local: API real, PostgreSQL de teste, proxy HTTP e controle de fixtures. As rotas de reset existem somente para a execução automatizada."""

from pathlib import Path
import json, subprocess, os, urllib.request, urllib.error, urllib.parse, threading, http.server, time, datetime, hashlib

ROOT = Path(__file__).resolve().parent
ENV = Path(
    os.environ.get("ELITE_RUNTIME_ROOT", str(Path.home() / ".elite-autodetail" / "ambiente"))
)
PG = Path(os.environ.get("ELITE_PG_BIN", str(ENV / "postgresql/pgsql/bin")))
JAVA_HOME = Path(os.environ.get("ELITE_JAVA_HOME", str(ENV / "jdk17/jdk-17.0.20.1+1")))
JAVA = JAVA_HOME / "bin/java.exe"
MAVEN = Path(os.environ.get("ELITE_MAVEN_CMD", str(ENV / "apache-maven-3.9.11/bin/mvn.cmd")))
DB = os.environ.get("ELITE_E2E_DB", "elite_e2e_20261124")
if not __import__("re").fullmatch("elite_e2e_[0-9A-Za-z_]+", DB):
    raise RuntimeError("Somente banco exclusivo elite_e2e_* é autorizado")


def sql(q):
    env = os.environ.copy()
    env["PGPASSWORD"] = "elite_aula14_local"
    p = subprocess.run(
        [
            str(PG / "psql.exe"),
            "-h",
            "127.0.0.1",
            "-p",
            "55434",
            "-U",
            "elite_test",
            "-d",
            DB,
            "-At",
            "-v",
            "ON_ERROR_STOP=1",
            "-c",
            q,
        ],
        env=env,
        text=True,
        capture_output=True,
        timeout=30,
        creationflags=134217728,
    )
    if p.returncode:
        raise RuntimeError(p.stderr)
    return p.stdout.strip()


def api(path, body=None, token=None, method=None):
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(
        "http://127.0.0.1:18080/api/" + path,
        data=data,
        method=method or ("POST" if data else "GET"),
        headers={
            "Content-Type": "application/json",
            **({"Authorization": "Bearer " + token} if token else {}),
        },
    )
    with urllib.request.urlopen(req, timeout=20) as response:
        body = response.read()
        return json.loads(body) if body.strip() else None


def iniciar_backend():
    env = os.environ.copy()
    env.update(JAVA_HOME=str(JAVA_HOME), PGPASSWORD="elite_aula14_local")
    p = subprocess.run(
        [
            str(PG / "psql.exe"),
            "-h",
            "127.0.0.1",
            "-p",
            "55434",
            "-U",
            "elite_test",
            "-d",
            "postgres",
            "-At",
            "-c",
            f"select 1 from pg_database where datname='{DB}'",
        ],
        env=env,
        capture_output=True,
        text=True,
        timeout=20,
    )
    if not p.stdout.strip():
        subprocess.run(
            [str(PG / "createdb.exe"), "-h", "127.0.0.1", "-p", "55434", "-U", "elite_test", DB],
            env=env,
            check=True,
            timeout=20,
        )
    with (ROOT / "build_backend.log").open("w") as out:
        p = subprocess.run(
            [
                str(MAVEN),
                *(["--offline"] if os.environ.get("ELITE_OFFLINE") == "1" else []),
                f"-Dmaven.repo.local={Path(os.environ.get('ELITE_MAVEN_REPO', str(ENV / 'm2')))}",
                "-DskipTests",
                "package",
            ],
            cwd=ROOT / "backend",
            env=env,
            stdout=out,
            stderr=subprocess.STDOUT,
            creationflags=134217728,
            timeout=300,
        )
        if p.returncode:
            raise RuntimeError("Build backend falhou; veja build_backend.log")
    agent = (
        Path(os.environ.get("ELITE_MAVEN_REPO", str(ENV / "m2")))
        / "org/jacoco/org.jacoco.agent/0.8.12/org.jacoco.agent-0.8.12-runtime.jar"
    )
    log = (ROOT / "backend_e2e.log").open("w")
    p = subprocess.Popen(
        [
            str(JAVA),
            f"-javaagent:{agent}=output=tcpserver,address=127.0.0.1,port=6301,includes=br.com.marquesautodetail.api.*",
            "-jar",
            str(ROOT / "backend/target/marques-autodetail-api-0.0.1-SNAPSHOT.jar"),
            "--server.port=18080",
            "--app.seed-demo=true",
            f"--spring.datasource.url=jdbc:postgresql://127.0.0.1:55434/{DB}",
            "--spring.datasource.username=elite_test",
            "--spring.datasource.password=elite_aula14_local",
            "--spring.jpa.hibernate.ddl-auto=update",
            "--app.jwt.secret=elite-e2e-test-secret-only-20261124-at-least-32-chars",
        ],
        stdout=log,
        stderr=subprocess.STDOUT,
        creationflags=134217728,
    )
    (ROOT / "backend.pid").write_text(str(p.pid))
    for _ in range(90):
        if p.poll() is not None:
            raise RuntimeError("API E2E encerrou durante a inicialização; veja backend_e2e.log")
        try:
            api("empresas/1")
            break
        except Exception:
            time.sleep(1)
    else:
        raise RuntimeError("API não iniciou")
    for suffix in ("a", "b"):
        try:
            api(
                "auth/register/cliente",
                {
                    "nome": "Cliente E2E " + suffix.upper(),
                    "email": f"cliente.{suffix}@example.test",
                    "senha": "senha-e2e-123",
                    "telefone": "11999990000",
                },
            )
        except urllib.error.HTTPError as e:
            if e.code not in (400, 409):
                raise
    return p


def fixtures():
    a = api("auth/login", {"email": "cliente.a@example.test", "senha": "senha-e2e-123"})
    b = api("auth/login", {"email": "cliente.b@example.test", "senha": "senha-e2e-123"})
    emp = api("auth/login", {"email": "empresa@marques.com", "senha": "123456"})
    return {
        "a": a,
        "b": b,
        "empresa": emp,
        "date": (datetime.date.today() + datetime.timedelta(days=2)).isoformat(),
        "closedDate": (datetime.date.today() + datetime.timedelta(days=3)).isoformat(),
        "empresaId": 1,
        "servicoId": 1,
    }


class Control(http.server.BaseHTTPRequestHandler):

    def do_GET(self):
        global online, events
        try:
            if self.path == "/reset":
                online = True
                events.clear()
                faults.clear()
                delays.clear()
                sql(
                    "TRUNCATE TABLE avaliacoes,favoritos,agendamentos RESTART IDENTITY CASCADE; UPDATE empresas SET nome_fantasia='Elite AutoDetail E2E',descricao='Empresa de teste ponta a ponta',media_avaliacao=0,aberta=true; UPDATE servicos SET nome='Lavagem E2E',duracao_minutos=60,ativo=true,preco=80 WHERE id=1; UPDATE servicos SET ativo=false WHERE id<>1; DELETE FROM horarios_disponiveis;"
                )
                sql(
                    "DELETE FROM horarios_disponiveis WHERE empresa_id<>1; DELETE FROM servicos WHERE empresa_id<>1; DELETE FROM empresas WHERE id<>1; DELETE FROM usuarios WHERE email LIKE 'ui.%@example.test';"
                )
                f = fixtures()
                day = (datetime.date.today() + datetime.timedelta(days=2)).strftime("%A").upper()
                sql(
                    f"INSERT INTO horarios_disponiveis(empresa_id,dia_semana,hora_inicio,hora_fim,ativo) VALUES(1,'{day}','09:00','12:00',true)"
                )
                result = f
            elif self.path == "/seed-catalogo-com-reservas":
                f = fixtures()
                nomes = ["Elite AutoDetail E2E"]
                for indice in range(2, 5):
                    nome = f"Empresa Catálogo {indice}"
                    api("auth/register/empresa", {
                        "nome": nome, "nomeFantasia": nome,
                        "email": f"ui.catalogo.{indice}@example.test", "senha": "senha-e2e-123",
                        "cnpj": f"{indice:012d}00",
                    })
                    nomes.append(nome)
                for hora in ("09:00", "10:00"):
                    api("agendamentos", {
                        "empresaId": 1, "servicoId": 1, "data": f["date"], "hora": hora,
                        "observacao": "Regressão do catálogo após duas reservas, ambiente local isolado.",
                    }, f["a"]["token"])
                result = {**f, "nomesEmpresas": nomes}
            elif self.path.startswith("/fault?"):
                query = urllib.parse.parse_qs(urllib.parse.urlsplit(self.path).query)
                path = query["path"][0]
                method = query.get("method", ["GET"])[0]
                status = int(query.get("status", ["500"])[0])
                if (
                    not path.startswith("/api/")
                    or method not in ("GET", "POST", "PUT", "DELETE")
                    or status not in (400, 401, 403, 404, 409, 500)
                ):
                    raise ValueError("Falha de teste inválida")
                faults[method, path] = status
                result = {"ok": True, "method": method, "path": path, "status": status}
            elif self.path.startswith("/delay?"):
                query = urllib.parse.parse_qs(urllib.parse.urlsplit(self.path).query)
                path = query["path"][0]
                milliseconds = int(query.get("ms", ["1000"])[0])
                if not path.startswith("/api/") or not 0 <= milliseconds <= 5000:
                    raise ValueError("Atraso de teste inválido")
                delays[path] = milliseconds / 1000
                result = {"ok": True}
            elif self.path == "/fault-clear":
                faults.clear()
                delays.clear()
                result = {"ok": True}
            elif self.path == "/events":
                result = {"eventos": list(events)}
            elif self.path == "/clear-events":
                events.clear()
                result = {"ok": True}
            elif self.path == "/offline":
                online = False
                result = {"online": False}
            elif self.path == "/online":
                online = True
                result = {"online": True}
            elif self.path == "/count":
                row = sql(
                    "SELECT row_to_json(r) FROM (SELECT cliente_id,empresa_id,servico_id,data,hora,status FROM agendamentos ORDER BY id DESC LIMIT 1) r"
                )
                result = {
                    "count": int(sql("SELECT COUNT(*) FROM agendamentos")),
                    "ratings": int(sql("SELECT COUNT(*) FROM avaliacoes")),
                    "status": sql("SELECT status FROM agendamentos ORDER BY id DESC LIMIT 1"),
                    "media": float(sql("SELECT media_avaliacao FROM empresas WHERE id=1") or 0),
                    "reserva": json.loads(row) if row else None,
                    "horarios": int(
                        sql("SELECT COUNT(*) FROM horarios_disponiveis WHERE ativo=true")
                    ),
                    "servicos": int(sql("SELECT COUNT(*) FROM servicos WHERE ativo=true")),
                    "favoritos": int(sql("SELECT COUNT(*) FROM favoritos")),
                    "cadastrosUi": int(
                        sql("SELECT COUNT(*) FROM usuarios WHERE email LIKE 'ui.%@example.test'")
                    ),
                    "empresaNome": sql("SELECT nome_fantasia FROM empresas WHERE id=1"),
                    "servicoNome": sql("SELECT nome FROM servicos WHERE id=1"),
                }
            elif self.path == "/desativar-servico":
                f = fixtures()
                api("servicos/1", None, f["empresa"]["token"], "DELETE")
                result = {"ok": True}
            elif self.path == "/clear-horarios":
                sql("DELETE FROM horarios_disponiveis")
                result = {"ok": True}
            elif self.path == "/favoritar":
                f = fixtures()
                api("favoritos/1", {}, f["a"]["token"])
                result = {"ok": True}
            elif self.path == "/desfavoritar":
                f = fixtures()
                api("favoritos/1", None, f["a"]["token"], "DELETE")
                result = {"ok": True}
            elif self.path == "/remote-book":
                f = fixtures()
                result = api(
                    "agendamentos",
                    {
                        "empresaId": 1,
                        "servicoId": 1,
                        "data": f["date"],
                        "hora": "09:00",
                        "observacao": "Reserva concorrente de cliente B via API real",
                    },
                    f["b"]["token"],
                )
            elif self.path == "/seed-pendente":
                f = fixtures()
                result = api(
                    "agendamentos",
                    {
                        "empresaId": 1,
                        "servicoId": 1,
                        "data": f["date"],
                        "hora": "09:00",
                        "observacao": "Fixture para fluxo UI",
                    },
                    f["a"]["token"],
                )
            elif self.path == "/seed-concluido":
                f = fixtures()
                r = api(
                    "agendamentos",
                    {
                        "empresaId": 1,
                        "servicoId": 1,
                        "data": f["date"],
                        "hora": "09:00",
                        "observacao": "Fixture concluída para avaliação UI",
                    },
                    f["a"]["token"],
                )
                api(f"agendamentos/{r['id']}/confirmar", {}, f["empresa"]["token"], "PUT")
                result = api(f"agendamentos/{r['id']}/concluir", {}, f["empresa"]["token"], "PUT")
            else:
                raise ValueError(self.path)
            data = json.dumps(result).encode()
            self.send_response(200)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(data)))
            self.end_headers()
            self.wfile.write(data)
        except Exception as e:
            self.send_response(500)
            self.end_headers()
            self.wfile.write(str(e).encode())

    def log_message(self, fmt, *args):
        print("CONTROL", fmt % args, flush=True)


online = True
events = []
faults = {}
delays = {}


class Proxy(http.server.BaseHTTPRequestHandler):

    def go(self):
        if not online:
            events.append({"metodo": self.command, "caminho": self.path, "status": 0})
            self.connection.close()
            return
        delay = delays.get(urllib.parse.urlsplit(self.path).path, 0)
        if delay:
            time.sleep(delay)
        injected = faults.get((self.command, urllib.parse.urlsplit(self.path).path))
        if injected is not None:
            data = json.dumps({"erro": "Resposta HTTP de teste injetada pelo proxy"}).encode()
            events.append(
                {
                    "metodo": self.command,
                    "caminho": self.path,
                    "status": injected,
                    "origem": "falha controlada no proxy",
                }
            )
            self.send_response(injected)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(data)))
            self.end_headers()
            self.wfile.write(data)
            return
        n = int(self.headers.get("Content-Length", "0"))
        body = self.rfile.read(n) if n else None
        req = urllib.request.Request(
            "http://127.0.0.1:18080" + self.path,
            data=body,
            method=self.command,
            headers={
                k: v
                for k, v in self.headers.items()
                if k.lower() not in ("host", "connection", "content-length")
            },
        )
        try:
            r = urllib.request.urlopen(req, timeout=30)
        except urllib.error.HTTPError as e:
            r = e
        data = r.read()
        events.append({"metodo": self.command, "caminho": self.path, "status": r.status})
        self.send_response(r.status)
        for k, v in r.headers.items():
            if k.lower() not in ("connection", "transfer-encoding", "content-length"):
                self.send_header(k, v)
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    do_GET = go
    do_POST = go
    do_PUT = go
    do_DELETE = go

    def log_message(self, fmt, *args):
        print("PROXY", fmt % args, flush=True)


if __name__ == "__main__":
    import sys

    if "--control-only" not in sys.argv:
        (ROOT / "ambiente_ativo.json").write_text(
            json.dumps(
                {
                    "banco": DB,
                    "api_porta": 18080,
                    "proxy_porta": 18081,
                    "controle_porta": 18082,
                    "inicio_cobertura": datetime.datetime.now(datetime.timezone.utc).isoformat(),
                    "pid_fixture": os.getpid(),
                    "escopo_cobertura": "Ciclo completo do processo da API: inicialização, seed inicial, fixtures e jornadas Android; sem reset de probes depois da inicialização.",
                },
                ensure_ascii=False,
                indent=2,
            ),
            encoding="utf-8",
        )
        iniciar_backend()
    threading.Thread(
        target=http.server.ThreadingHTTPServer(("127.0.0.1", 18082), Control).serve_forever,
        daemon=True,
    ).start()
    print("API real 18080, proxy falhas18081, controle fixture18082, PostgreSQL " + DB, flush=True)
    http.server.ThreadingHTTPServer(("127.0.0.1", 18081), Proxy).serve_forever()
