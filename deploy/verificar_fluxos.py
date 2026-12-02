"""Verificação funcional real da API publicada, usando uma conta temporária identificada."""
from pathlib import Path
import argparse, datetime, json, secrets, time, urllib.error
from seed_demo import Api

def verificar(base, arquivo, output):
    cfg=json.loads(Path(arquivo).read_text(encoding='utf8'));api=Api(base);steps=[]
    qa={'nome':'Verificação técnica temporária','email':'verificacao-'+secrets.token_hex(6)+'@elite-demo.example','senha':secrets.token_urlsafe(18),'telefone':'(11) 00000-0000'}
    cleanup=f'''BEGIN;
DELETE FROM avaliacoes WHERE cliente_id = (SELECT id FROM usuarios WHERE email = '{qa['email']}');
DELETE FROM favoritos WHERE cliente_id = (SELECT id FROM usuarios WHERE email = '{qa['email']}');
DELETE FROM agendamentos WHERE cliente_id = (SELECT id FROM usuarios WHERE email = '{qa['email']}');
DELETE FROM usuarios WHERE email = '{qa['email']}';
UPDATE empresas SET media_avaliacao = COALESCE((SELECT AVG(nota) FROM avaliacoes WHERE empresa_id = empresas.id), 0);
COMMIT;
'''
    Path(output).with_suffix('.limpeza.sql').write_text(cleanup,encoding='utf8')
    def check(name,condition):
        if not condition: raise AssertionError(name)
        steps.append({'verificacao':name,'resultado':'APROVADO'})
    def erro(name,fn,allowed):
        try: fn()
        except urllib.error.HTTPError as e: check(name,e.code in allowed)
        else: raise AssertionError(name+' não bloqueou a operação.')
    started=time.monotonic();api.call('auth/register/cliente',qa)
    auth=api.call('auth/login',{'email':qa['email'],'senha':qa['senha']});token=auth['token']
    check('Login da conta temporária como CLIENTE',auth['role']=='CLIENTE')
    me=api.call('auth/me',token=token);check('Sessão JWT identifica o cliente correto',me['email']==qa['email'])
    firms=api.call('empresas/proximas?lat=-23.5505&lng=-46.6333',token=token)
    check('Catálogo contém as quatro empresas fictícias',len(firms)==4)
    check('Empresas ordenadas pela distância', [f['distanciaKm'] for f in firms]==sorted(f['distanciaKm'] for f in firms))
    firm=firms[0];eid=firm['id']
    owner=next(x for x in cfg['empresas'] if x['nomeFantasia']==firm['nomeFantasia'])
    owner_auth=api.call('auth/login',{'email':owner['email'],'senha':owner['senha']});ot=owner_auth['token']
    check('Login do proprietário como EMPRESA',owner_auth['role']=='EMPRESA' and owner_auth['empresaId']==eid)
    services=api.call(f'empresas/{eid}/servicos',token=token);check('Empresa tem três serviços',len(services)==3)
    erro('Cliente não pode editar empresa alheia',lambda:api.call(f'empresas/{eid}',{'descricao':'Operação que deve ser bloqueada'},token,'PUT'),{403})
    serv=services[0];date=(datetime.date.today()+datetime.timedelta(days=1)).isoformat()
    slots=api.call(f'empresas/{eid}/horarios/disponiveis?servicoId={serv["id"]}&data={date}',token=token)
    check('Horários disponíveis calculados pela API',len(slots)>0)
    request={'empresaId':eid,'servicoId':serv['id'],'data':date,'hora':slots[0],'observacao':'Verificação automática da publicação, dados fictícios.'}
    booking=api.call('agendamentos',request,token);bid=booking['id']
    check('Reserva gravada como PENDENTE',booking['status']=='PENDENTE')
    check('Cliente consulta a reserva',any(x['id']==bid for x in api.call('agendamentos/me',token=token)))
    check('Empresa consulta a mesma reserva',any(x['id']==bid for x in api.call(f'empresas/{eid}/agendamentos',token=ot)))
    confirmed=api.call(f'agendamentos/{bid}/confirmar',token=ot,method='PUT')
    check('Empresa confirma o atendimento',confirmed['status']=='CONFIRMADO')
    concluded=api.call(f'agendamentos/{bid}/concluir',token=ot,method='PUT')
    check('Empresa conclui o atendimento',concluded['status']=='CONCLUIDO')
    review={'empresaId':eid,'agendamentoId':bid,'nota':5,'comentario':'Avaliação técnica temporária; será removida após a verificação.'}
    api.call('avaliacoes',review,token)
    reviews=api.call(f'empresas/{eid}/avaliacoes',token=token)
    check('Avaliação vinculada ao atendimento concluído',len(reviews)==1)
    erro('Segunda avaliação do mesmo atendimento é bloqueada',lambda:api.call('avaliacoes',review,token),{400,409})
    api.call(f'favoritos/{eid}',token=token,method='POST')
    check('Favorito persiste na API',any(x['id']==eid for x in api.call('favoritos/me',token=token)))
    api.call(f'favoritos/{eid}',token=token,method='DELETE')
    check('Favorito removido corretamente',not any(x['id']==eid for x in api.call('favoritos/me',token=token)))
    actual=api.call(f'empresas/{eid}')
    check('Atualização bloqueada não alterou a descrição',actual['descricao']==owner['descricao'])
    result={'api':base,'data_utc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'verificacoes':steps,'aprovadas':len(steps),'tempo_total_s':round(time.monotonic()-started,3),'cliente_temporario':qa['email'],'limpeza_necessaria':True,'arquivo_limpeza':str(Path(output).with_suffix('.limpeza.sql')),'conta_principal_nao_utilizada':True}
    Path(output).write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding='utf8')
    print(json.dumps(result,ensure_ascii=False))
    return result

if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--base-url',required=True);p.add_argument('--credentials',required=True);p.add_argument('--output',required=True)
    a=p.parse_args();verificar(a.base_url,a.credentials,a.output)
