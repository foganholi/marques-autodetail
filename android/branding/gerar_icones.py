"""Gera os recursos Android a partir da imagem original da marca.

Uso: python android/branding/gerar_icones.py
Dependência apenas para regenerar os arquivos: Pillow (python -m pip install Pillow).
O aplicativo usa os PNG/WebP prontos e não depende deste script.
"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageOps

BASE = Path(__file__).resolve().parent
RES = BASE.parent / 'app/src/main/res'
MARCA = Image.open(BASE / 'elite_autodetail_master.png').convert('RGB')
FUNDO = '#0A0F1A'

def quadrado(tamanho, escala=1.0):
    tela = Image.new('RGB', (tamanho, tamanho), FUNDO)
    lado = round(tamanho * escala)
    imagem = ImageOps.fit(MARCA, (lado, lado), method=Image.Resampling.LANCZOS)
    tela.paste(imagem, ((tamanho - lado) // 2, (tamanho - lado) // 2))
    return tela

saida = RES / 'drawable-nodpi'
saida.mkdir(exist_ok=True)
quadrado(1024).save(saida / 'elite_logo.png')
frente = quadrado(1080, .88)
frente.save(saida / 'elite_launcher_foreground.png')
# A versão monocromática acompanha o tema escolhido no launcher do Android.
mono = Image.new('RGBA', frente.size, (255, 255, 255, 0))
mono.putalpha(frente.convert('L').point(lambda v: 255 if v > 85 else 0))
mono.save(saida / 'elite_launcher_monochrome.png')

for densidade, tamanho in [('mdpi', 48), ('hdpi', 72), ('xhdpi', 96), ('xxhdpi', 144), ('xxxhdpi', 192)]:
    pasta = RES / ('mipmap-' + densidade)
    imagem = quadrado(tamanho)
    imagem.save(pasta / 'ic_launcher.webp', lossless=True)
    redonda = imagem.convert('RGBA')
    mascara = Image.new('L', redonda.size, 0)
    ImageDraw.Draw(mascara).ellipse((0, 0, tamanho - 1, tamanho - 1), fill=255)
    redonda.putalpha(mascara)
    redonda.save(pasta / 'ic_launcher_round.webp', lossless=True)

(RES / 'drawable/ic_launcher_background.xml').write_text('''<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <solid android:color="#0A0F1A" />
</shape>
''', encoding='utf8')
(RES / 'drawable/ic_launcher_foreground.xml').write_text('''<?xml version="1.0" encoding="utf-8"?>
<bitmap xmlns:android="http://schemas.android.com/apk/res/android"
    android:src="@drawable/elite_launcher_foreground" android:gravity="fill" />
''', encoding='utf8')
for arquivo in (RES / 'mipmap-anydpi-v26').glob('ic_launcher*.xml'):
    texto = arquivo.read_text(encoding='utf8')
    texto = texto.replace('<monochrome android:drawable="@drawable/ic_launcher_foreground" />', '<monochrome android:drawable="@drawable/elite_launcher_monochrome" />')
    arquivo.write_text(texto, encoding='utf8')
for nome in ['activity_login.xml', 'activity_cadastro.xml']:
    arquivo = RES / 'layout' / nome
    texto = arquivo.read_text(encoding='utf8').replace('android:src="@mipmap/ic_launcher"', 'android:src="@drawable/elite_logo"')
    arquivo.write_text(texto, encoding='utf8')
print('Marca aplicada: ícone, ícone redondo, ícone adaptativo, login e cadastro.')
