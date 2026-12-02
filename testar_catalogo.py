"""Confere quatro empresas acessíveis por rolagem após duas reservas, usando banco local isolado."""

import argparse
import datetime
import json
import uuid
import projeto


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--offline', action='store_true')
    args = parser.parse_args()
    ciclo = 'regressao-catalogo-'+datetime.datetime.now().strftime('%Y%m%d-%H%M%S')+'-'+uuid.uuid4().hex[:5]
    pasta = projeto.e2e(
        projeto.configuracao(), ciclo, amostra=False, offline=args.offline,
        classes='com.MatheusFoganholi.marquesautodetail.CatalogoCompletoRegressionTest',
    )
    dados = projeto.resultados_junit(pasta/'junit')
    if dados['executados'] != 1 or dados['aprovados'] != 1 or dados['falhas'] or dados['erros']:
        raise RuntimeError('A regressão do catálogo não foi aprovada: '+json.dumps(dados))
    resumo = {'ciclo':ciclo,'tipo':'regressao_adicional_catalogo','estado':'CONCLUIDO',**dados,
              'cenario':'Quatro empresas acessíveis por gesto de rolagem após duas reservas e retorno do perfil e histórico.',
              'ambiente':'Emulador, API e PostgreSQL locais isolados; não acessa os dados da VPS.'}
    (pasta/'resumo_regressao.json').write_text(json.dumps(resumo,ensure_ascii=False,indent=2),encoding='utf8')
    print(json.dumps(resumo,ensure_ascii=False,indent=2))


if __name__ == '__main__':
    main()
