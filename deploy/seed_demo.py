"""Cria dados explicitamente fictícios pela API, usando as mesmas validações do aplicativo."""
from pathlib import Path
import argparse, datetime, json, ssl, time, urllib.error, urllib.request

DIAS=['MONDAY','TUESDAY','WEDNESDAY','THURSDAY','FRIDAY','SATURDAY','SUNDAY']

class Api:
    def __init__(self, base):
        self.base=base.rstrip('/')+'/'

    def call(self, path, body=None, token=None, method=None):
        data=json.dumps(body,ensure_ascii=False).encode('utf8') if body is not None else None
        req=urllib.request.Request(self.base+path.lstrip('/'),data=data,method=method or ('POST' if data is not None else 'GET'),headers={'Content-Type':'application/json',**({'Authorization':'Bearer '+token} if token else {})})
        with urllib.request.urlopen(req,timeout=30) as r:
            raw=r.read()
            return json.loads(raw) if raw.strip() else None

def autenticar(api, conta, perfil):
    registro={'nome':conta['nome'],'email':conta['email'],'senha':conta['senha'],'telefone':conta.get('telefone','(11) 00000-0000')}
    if perfil=='empresa': registro['nomeFantasia']=conta['nomeFantasia']
    if perfil == 'empresa':
        registro['cnpj'] = conta.get('cnpj', '00000000000191')
    try:
        api.call('auth/register/'+perfil,registro)
    except urllib.error.HTTPError as err:
        # Uma execução interrompida pode ser retomada somente com a credencial já gerada.
        if err.code not in (400,409): raise
    auth=api.call('auth/login',{'email':conta['email'],'senha':conta['senha']})
    expected='EMPRESA' if perfil=='empresa' else 'CLIENTE'
    if auth['role']!=expected: raise RuntimeError('Perfil divergente para '+conta['email'])
    return auth

def importar(base, arquivo, output):
    cfg=json.loads(Path(arquivo).read_text(encoding='utf8'))
    api=Api(base)
    expected={c['nomeFantasia'] for c in cfg['empresas']}
    existentes=api.call('empresas')
    if any(c['nomeFantasia'] not in expected for c in existentes):
        raise RuntimeError('A base contém outras empresas. A importação exige a base exclusiva de apresentação; nenhum dado foi apagado.')
    cliente=autenticar(api,cfg['cliente'],'cliente')
    resultados=[]
    for conta in cfg['empresas']:
        login=autenticar(api,conta,'empresa')
        empresa=login['empresaId'];token=login['token']
        perfil={k:conta[k] for k in ['nomeFantasia','descricao','telefone','rua','numero','bairro','cidade','estado','latitude','longitude']}
        perfil.update(aberta=True)
        api.call('empresas/'+str(empresa),perfil,token,'PUT')
        atuais=api.call(f'empresas/{empresa}/servicos',token=token)
        for servico in conta['servicos']:
            encontrado=next((s for s in atuais if s['nome']==servico['nome']),None)
            if encontrado:
                api.call('servicos/'+str(encontrado['id']),servico,token,'PUT')
            else:
                api.call(f'empresas/{empresa}/servicos',servico,token)
        horarios=api.call(f'empresas/{empresa}/horarios',token=token)
        for dia in DIAS:
            if not any(h['diaSemana']==dia for h in horarios):
                api.call(f'empresas/{empresa}/horarios',{'diaSemana':dia,'horaInicio':'08:00:00','horaFim':'20:00:00'},token)
        servicos=api.call(f'empresas/{empresa}/servicos',token=token)
        horarios=api.call(f'empresas/{empresa}/horarios',token=token)
        if len(servicos)!=3 or len(horarios)!=7:
            raise RuntimeError('Quantidade divergente de serviços/expedientes em '+conta['nomeFantasia'])
        resultados.append({'id':empresa,'empresa':conta['nomeFantasia'],'bairro':conta['bairro'],'servicos':len(servicos),'expedientes':len(horarios)})
    catalogo=api.call('empresas/proximas?lat=-23.5505&lng=-46.6333',token=cliente['token'])
    if len(catalogo)!=4 or {x['nomeFantasia'] for x in catalogo}!=expected:
        raise RuntimeError('O catálogo final não corresponde às quatro empresas fictícias.')
    result={'concluido_em':datetime.datetime.now(datetime.timezone.utc).isoformat(),'api':base,'dados_ficticios':True,'cliente_criado_e_login_verificado':True,'empresas':resultados,'quantidade_empresas':len(catalogo),'quantidade_servicos':sum(x['servicos'] for x in resultados),'quantidade_expedientes':sum(x['expedientes'] for x in resultados),'avaliacoes_inventadas':False,'catalogo_por_distancia':[{'nome':c['nomeFantasia'],'distancia_km':c['distanciaKm']} for c in catalogo]}
    Path(output).write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding='utf8')
    print(json.dumps(result,ensure_ascii=False))
    return result

if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('--base-url',required=True)
    p.add_argument('--credentials',required=True)
    p.add_argument('--output',required=True)
    a=p.parse_args()
    importar(a.base_url,a.credentials,a.output)
