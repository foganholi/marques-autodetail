"""Executa os casos da entrega ou verifica contas novas na API HTTPS de apresentação."""

from pathlib import Path
import argparse
import datetime as dt
import json
import secrets
import sys
import time
import urllib.error
import urllib.request
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parent
DEFAULT_API = 'https://elite-9a6d47.89-117-144-81.sslip.io/api/'


def gravar(path, data):
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2), encoding='utf8')


def testes_locais(out, offline):
    """Reutiliza os seletores da entrega, sem executar os testes contra o banco público."""
    import projeto
    results = []
    for kind in ('unitarios', 'integracao'):
        projeto.testes(projeto.configuracao(), kind, offline=offline, suite='entrega')
        folder = Path((ROOT/'.local/ultimo-ciclo.txt').read_text(encoding='utf8'))
        result = json.loads((folder/'resultado.json').read_text(encoding='utf8'))
        for module in result['modulos']:
            xml = Path(module['pasta'])/'site/jacoco/jacoco.xml'
            counters = ET.parse(xml).getroot().findall('counter')
            module['cobertura'] = {}
            for counter in counters:
                if counter.get('type') in ('LINE', 'INSTRUCTION'):
                    hit, missed = int(counter.get('covered')), int(counter.get('missed'))
                    module['cobertura'][counter.get('type')] = {
                        'cobertos': hit, 'nao_cobertos': missed,
                        'percentual': round(100*hit/(hit+missed), 2) if hit+missed else None,
                    }
        results.append(result)
        gravar(out/'junit_jacoco.json', results)
    return results


def verificar_online(base, out):
    """Cria somente contas temporárias próprias e registra o resultado de cada verificação."""
    if not base.startswith('https://'):
        raise ValueError('A verificação online exige HTTPS.')
    base = base.rstrip('/')+'/'
    run_id = secrets.token_hex(8)
    customer = {'nome': 'QA Cliente Temporario', 'email': f'qa-cliente-{run_id}@elite-demo.example', 'senha': secrets.token_urlsafe(18)}
    owner = {'nome': 'QA Empresa Temporaria', 'nomeFantasia': f'QA Temporaria {run_id}', 'email': f'qa-empresa-{run_id}@elite-demo.example', 'senha': secrets.token_urlsafe(18)}
    owner['cnpj'] = '00000000000191'
    # As credenciais e o SQL são gerados antes da primeira alteração para permitir limpeza após falhas.
    gravar(out/'contas_temporarias.json', {'cliente': customer, 'empresa': owner})
    cleanup = f"""BEGIN;
CREATE TEMP TABLE qa_usuarios ON COMMIT DROP AS SELECT id FROM usuarios WHERE email IN ('{customer['email']}', '{owner['email']}');
CREATE TEMP TABLE qa_empresas ON COMMIT DROP AS SELECT id, endereco_id FROM empresas WHERE usuario_id IN (SELECT id FROM qa_usuarios);
DELETE FROM avaliacoes WHERE cliente_id IN (SELECT id FROM qa_usuarios) OR empresa_id IN (SELECT id FROM qa_empresas);
DELETE FROM favoritos WHERE cliente_id IN (SELECT id FROM qa_usuarios) OR empresa_id IN (SELECT id FROM qa_empresas);
DELETE FROM agendamentos WHERE cliente_id IN (SELECT id FROM qa_usuarios) OR empresa_id IN (SELECT id FROM qa_empresas);
DELETE FROM horarios_disponiveis WHERE empresa_id IN (SELECT id FROM qa_empresas);
DELETE FROM servicos WHERE empresa_id IN (SELECT id FROM qa_empresas);
DELETE FROM empresas WHERE id IN (SELECT id FROM qa_empresas);
DELETE FROM enderecos WHERE id IN (SELECT endereco_id FROM qa_empresas);
DELETE FROM usuarios WHERE id IN (SELECT id FROM qa_usuarios);
COMMIT;
"""
    (out/'limpeza_contas_temporarias.sql').write_bytes(cleanup.encode('utf8'))
    report = {'api': base, 'inicio': dt.datetime.now().astimezone().isoformat(), 'verificacoes': [], 'estado': 'EM_EXECUCAO', 'limpeza_pendente': True}

    def request(path, data=None, token=None, method=None):
        encoded = json.dumps(data).encode() if data is not None else None
        headers = {'Content-Type': 'application/json'}
        if token:
            headers['Authorization'] = 'Bearer '+token
        req = urllib.request.Request(base+path, encoded, headers, method=method or ('POST' if data is not None else 'GET'))
        with urllib.request.urlopen(req, timeout=25) as response:
            raw = response.read()
            return json.loads(raw) if raw.strip() else None

    def check(label, condition):
        report['verificacoes'].append({'verificacao': label, 'resultado': 'APROVADO' if condition else 'FALHOU'})
        gravar(out/'online.json', report)
        if not condition:
            raise AssertionError(label)

    def blocked(label, action, expected):
        try:
            action()
        except urllib.error.HTTPError as error:
            check(label, error.code in expected)
        else:
            check(label, False)

    started = time.monotonic()
    try:
        firms = request('empresas')
        check('Catálogo HTTPS responde e contém as quatro empresas de demonstração', {'Brilho Paulista — Demonstração','Vila Clean — Demonstração','Sul Prime — Demonstração','Norte Shine — Demonstração'}.issubset({f['nomeFantasia'] for f in firms}))
        blocked('Histórico privado exige autenticação', lambda: request('agendamentos/me'), {401})
        registered = request('auth/register/cliente', customer)
        check('Cadastro de cliente novo retorna sessão válida', registered['role']=='CLIENTE' and bool(registered['token']))
        blocked('E-mail repetido não cria segunda conta', lambda: request('auth/register/cliente', customer), {400,409})
        blocked('E-mail malformado é recusado', lambda: request('auth/register/cliente', {**customer,'email':'email-invalido'}), {400})
        blocked('Senha errada não autentica', lambda: request('auth/login', {'email':customer['email'],'senha':'senha-incorreta'}), {401})
        login = request('auth/login', {'email':customer['email'],'senha':customer['senha']})
        token = login['token']
        check('Conta recém-criada faz novo login', login['id']==registered['id'])
        me = request('auth/me', token=token)
        check('Sessão identifica corretamente a nova conta', me['email']==customer['email'] and me['role']=='CLIENTE')
        auth_owner = request('auth/register/empresa', owner)
        eid, ot = auth_owner['empresaId'], auth_owner['token']
        check('Cadastro de empresa cria vínculo com proprietário', auth_owner['role']=='EMPRESA' and isinstance(eid,int))
        company_login = request('auth/login', {'email':owner['email'],'senha':owner['senha']})
        check('Empresa nova consegue entrar novamente', company_login['empresaId']==eid)
        profile = {'nomeFantasia':owner['nomeFantasia'],'descricao':'Empresa temporária exclusiva de verificação; será removida.','telefone':'(11) 0000-0000','rua':'Rua Fictícia QA','numero':'1','bairro':'Centro','cidade':'São Paulo','estado':'SP','latitude':-23.55,'longitude':-46.63,'aberta':True}
        request(f'empresas/{eid}', profile, ot, 'PUT')
        check('Empresa configura e consulta o próprio perfil', request(f'empresas/{eid}')['descricao']==profile['descricao'])
        blocked('Cliente não pode alterar uma empresa', lambda: request(f'empresas/{eid}', {'descricao':'Alteração indevida'}, token, 'PUT'), {403})
        service = request(f'empresas/{eid}/servicos', {'nome':'Lavagem QA','descricao':'Serviço temporário de verificação','preco':80.0,'duracaoMinutos':60}, ot)
        sid = service['id']
        check('Empresa nova cadastra serviço persistente', any(s['id']==sid for s in request(f'empresas/{eid}/servicos')))
        date = dt.date.today()+dt.timedelta(days=2)
        day = ['MONDAY','TUESDAY','WEDNESDAY','THURSDAY','FRIDAY','SATURDAY','SUNDAY'][date.weekday()]
        request(f'empresas/{eid}/horarios', {'diaSemana':day,'horaInicio':'08:00:00','horaFim':'18:00:00'}, ot)
        slots = request(f'empresas/{eid}/horarios/disponiveis?servicoId={sid}&data={date}')
        check('Expediente e duração produzem horários disponíveis', bool(slots))
        booking = request('agendamentos', {'empresaId':eid,'servicoId':sid,'data':str(date),'hora':slots[0],'observacao':'Verificação temporária de conta nova.'}, token)
        bid = booking['id']
        check('Cliente novo cria reserva PENDENTE', booking['status']=='PENDENTE')
        check('Cliente consulta sua reserva persistida', any(b['id']==bid for b in request('agendamentos/me',token=token)))
        check('Empresa recebe a mesma reserva', any(b['id']==bid for b in request(f'empresas/{eid}/agendamentos',token=ot)))
        check('Empresa confirma o atendimento', request(f'agendamentos/{bid}/confirmar',token=ot,method='PUT')['status']=='CONFIRMADO')
        check('Empresa conclui o atendimento', request(f'agendamentos/{bid}/concluir',token=ot,method='PUT')['status']=='CONCLUIDO')
        review = {'empresaId':eid,'agendamentoId':bid,'nota':5,'comentario':'Avaliação temporária de verificação.'}
        created_review = request('avaliacoes',review,token)
        check('Cliente avalia o próprio atendimento concluído', any(r['id']==created_review['id'] for r in request(f'empresas/{eid}/avaliacoes')))
        blocked('Avaliação repetida é bloqueada',lambda:request('avaliacoes',review,token),{400,409})
        request(f'favoritos/{eid}',token=token,method='POST')
        check('Cliente novo adiciona favorito',any(f['id']==eid for f in request('favoritos/me',token=token)))
        request(f'favoritos/{eid}',token=token,method='DELETE')
        check('Cliente novo remove favorito',not any(f['id']==eid for f in request('favoritos/me',token=token)))
        request(f'servicos/{sid}',{'preco':90.0,'duracaoMinutos':90},ot,'PUT')
        check('Empresa atualiza preço e duração',any(s['id']==sid and s['preco']==90 and s['duracaoMinutos']==90 for s in request(f'empresas/{eid}/servicos')))
        request(f'servicos/{sid}',token=ot,method='DELETE')
        check('Serviço desativado sai do catálogo',not any(s['id']==sid for s in request(f'empresas/{eid}/servicos')))
        report['estado'] = 'CONCLUIDO'
    except Exception as error:
        report['estado'] = 'FALHOU'
        report['erro'] = type(error).__name__+': '+str(error)
        raise
    finally:
        report['fim'] = dt.datetime.now().astimezone().isoformat()
        report['tempo_total_s'] = round(time.monotonic()-started,3)
        report['aprovadas'] = sum(v['resultado']=='APROVADO' for v in report['verificacoes'])
        gravar(out/'online.json',report)
        print(json.dumps({'estado':report['estado'],'aprovadas':report['aprovadas'],'resultado':str(out/'online.json'),'limpeza_sql':str(out/'limpeza_contas_temporarias.sql')},ensure_ascii=False))
    return report


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--tipo',choices=['testes','online'],required=True)
    parser.add_argument('--offline',action='store_true')
    parser.add_argument('--base-url',default=DEFAULT_API)
    args = parser.parse_args()
    out = ROOT/'.local'/('revisao-apresentacao-'+dt.datetime.now().strftime('%Y%m%d-%H%M%S')+'-'+secrets.token_hex(3))
    out.mkdir(parents=True)
    print('PASTA DA VERIFICAÇÃO: '+str(out),flush=True)
    if args.tipo=='testes':
        testes_locais(out,args.offline)
    else:
        verificar_online(args.base_url,out)


if __name__=='__main__':
    main()
