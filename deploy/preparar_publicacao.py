"""Prepara o pacote privado de publicação e preserva as credenciais entre execuções."""
from pathlib import Path
import hashlib, json, secrets, shutil, string, tarfile

ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'.local/publicacao_20261202'
BUNDLE=OUT/'bundle'
OUT.mkdir(parents=True,exist_ok=True);BUNDLE.mkdir(exist_ok=True)
private=OUT/'configuracao_privada.json'

def senha():
    alphabet='ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789'
    return 'Elite-'+''.join(secrets.choice(alphabet) for _ in range(10))

if private.exists():
    cfg=json.loads(private.read_text(encoding='utf8'))
else:
    cfg={'host':'elite-'+secrets.token_hex(3)+'.89-117-144-81.sslip.io','ip':'89.117.144.81','postgres_admin_password':secrets.token_urlsafe(36),'database_password':secrets.token_urlsafe(36),'jwt_secret':secrets.token_urlsafe(64),
         'cliente':{'nome':'Cliente Apresentação','email':'cliente@elite-demo.example','senha':senha(),'telefone':'(11) 00000-0000'},'empresas':[]}
    companies=[
        ('Brilho Paulista — Demonstração','centro','Centro',-23.5505,-46.6333),
        ('Vila Clean — Demonstração','vilamariana','Vila Mariana',-23.5893,-46.6357),
        ('Sul Prime — Demonstração','santoamaro','Santo Amaro',-23.6535,-46.7074),
        ('Norte Shine — Demonstração','santana','Santana',-23.4999,-46.6253)]
    for i,(name,email,area,lat,lng) in enumerate(companies):
        cfg['empresas'].append({'nome':name,'nomeFantasia':name,'email':email+'@elite-demo.example','senha':senha(),'telefone':'(11) 0000-0000','descricao':'Empresa fictícia criada exclusivamente para a apresentação acadêmica do Elite AutoDetail. Localização aproximada na região de '+area+'.','rua':'Alameda Fictícia de Demonstração','numero':str(100+i*100),'bairro':area,'cidade':'São Paulo','estado':'SP','latitude':lat,'longitude':lng,'servicos':[
            {'nome':'Lavagem completa','descricao':'Serviço demonstrativo: limpeza externa, interna e acabamento.','preco':79.90+i*10,'duracaoMinutos':60},
            {'nome':'Higienização interna','descricao':'Serviço demonstrativo: limpeza de bancos, carpetes e painel.','preco':149.90+i*10,'duracaoMinutos':120},
            {'nome':'Polimento técnico','descricao':'Serviço demonstrativo: tratamento e acabamento da pintura.','preco':249.90+i*20,'duracaoMinutos':180}]})
    private.write_text(json.dumps(cfg,ensure_ascii=False,indent=2),encoding='utf8')

for name in ['compose.yaml','Caddyfile','init-db.sh','bootstrap.sh','backup.sh','seed_demo.py','verificar_fluxos.py']:
    (BUNDLE/name).write_bytes((ROOT/'deploy'/name).read_text(encoding='utf8').encode('utf8'))
shutil.copytree(ROOT/'deploy/www',BUNDLE/'www',dirs_exist_ok=True)
shutil.copy2(ROOT/'android/branding/elite_autodetail_master.png',BUNDLE/'www/logo.png')
for folder in ['downloads','backups']: (BUNDLE/folder).mkdir(exist_ok=True)
(BUNDLE/'backend').mkdir(exist_ok=True)
for name in ['pom.xml','Dockerfile']:
    (BUNDLE/'backend'/name).write_bytes((ROOT/'backend'/name).read_text(encoding='utf8').encode('utf8'))
shutil.copytree(ROOT/'backend/src/main',BUNDLE/'backend/src/main',dirs_exist_ok=True)
(BUNDLE/'.env').write_bytes(('\n'.join(['ELITE_HOST='+cfg['host'],'POSTGRES_ADMIN_PASSWORD='+cfg['postgres_admin_password'],'DATABASE_PASSWORD='+cfg['database_password'],'JWT_SECRET='+cfg['jwt_secret']])+'\n').encode('utf8'))
(BUNDLE/'contas_demo.json').write_text(json.dumps({'cliente':cfg['cliente'],'empresas':cfg['empresas']},ensure_ascii=False,indent=2),encoding='utf8')
apk=ROOT/'android/app/build/outputs/apk/online/app-online.apk'
build_cfg=ROOT/'android/app/build/generated/source/buildConfig/online/com/MatheusFoganholi/marquesautodetail/BuildConfig.java'
if apk.exists() and build_cfg.exists():
    code=build_cfg.read_text(encoding='utf8')
    if 'https://'+cfg['host']+'/api/' not in code or 'boolean DEBUG = false' not in code:
        raise RuntimeError('O APK existente não corresponde ao domínio desta publicação.')
    shutil.copy2(apk,BUNDLE/'downloads/EliteAutoDetail-Apresentacao.apk')
lines=['ELITE AUTODETAIL — CONTAS DE APRESENTAÇÃO','Dados fictícios. Estes e-mails identificam contas do aplicativo e não são caixas postais.','Página do aplicativo: https://'+cfg['host']+'/', '']
for role,accounts in [('CLIENTE',[cfg['cliente']]),('EMPRESA',cfg['empresas'])]:
    for a in accounts:
        lines.extend([role+' — '+a.get('nomeFantasia',a['nome']),'E-mail: '+a['email'],'Senha: '+a['senha'],''])
(OUT/'Contas_Apresentacao.txt').write_text('\n'.join(lines),encoding='utf8')
(OUT/'publicacao.json').write_text(json.dumps({'ip':cfg['ip'],'host':cfg['host'],'api':'https://'+cfg['host']+'/api/','apk':'https://'+cfg['host']+'/downloads/EliteAutoDetail-Apresentacao.apk','dados_ficticios':True,'cliente':cfg['cliente']['email'],'empresas':[{'nome':c['nomeFantasia'],'email':c['email'],'bairro':c['bairro']} for c in cfg['empresas']]},ensure_ascii=False,indent=2),encoding='utf8')
archive=OUT/'elite-publicacao-privada.tar.gz'
with tarfile.open(archive,'w:gz') as tar:
    for item in BUNDLE.iterdir(): tar.add(item,arcname=item.name)
print(json.dumps({'pacote':str(archive),'sha256':hashlib.sha256(archive.read_bytes()).hexdigest(),'host':cfg['host'],'cliente':1,'empresas':4,'servicos':12,'expedientes':28,'credenciais_salvas_em':str(OUT/'Contas_Apresentacao.txt')},ensure_ascii=False))
