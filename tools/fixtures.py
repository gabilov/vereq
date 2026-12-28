"""Run with reportlab 4.4.9 and Pillow. Output stays in ignored fixtures/."""
import argparse
import os
from pathlib import Path
from reportlab.pdfgen import canvas
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.lib.utils import ImageReader
from PIL import Image, ImageDraw

args = argparse.ArgumentParser()
args.add_argument('--font', default='C:/Windows/Fonts/arial.ttf' if os.name=='nt' else '/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf')
args.add_argument('--stress', type=int, choices=[500,1024])
args.add_argument('--long', type=int, default=2000)
opts = args.parse_args()
pdfmetrics.registerFont(TTFont('AZ', opts.font))
root = Path('fixtures')
root.mkdir(exist_ok=True)

def make(name, count, mixed=False):
    path = root/(name+'.pdf')
    c = canvas.Canvas(str(path), invariant=1, pageCompression=1)
    for page in range(1,count+1):
        w,h = (800,480) if mixed and page%2==0 else (480,720)
        c.setPageSize((w,h))
        bg,fg = ('#173B3D','#FAE9C8') if page==1 else ('#FFFAF1','#182832')
        c.setFillColor(bg)
        c.rect(0,0,w,h,stroke=0,fill=1)
        c.setStrokeColor('#BD9456')
        c.rect(14,14,w-28,h-28)
        c.setFillColor(fg)
        c.setFont('AZ',14)
        for x,y,t in [(22,h-36,'TL • 1'),(w-70,h-36,'TR • 2'),(22,22,'BL • 3'),(w-70,22,'BR • 4')]:
            c.drawString(x,y,t)
        c.setFont('AZ',22)
        c.drawString(42,h-96,'QƏRB  →  ŞƏRQ')
        c.setFont('AZ',94)
        c.drawString(36,h-210,f'{page:02}')
        c.setFont('AZ',16)
        c.drawString(42,h-260,'Ə ə Ğ ğ İ ı Ö ö Ş ş Ü ü Ç ç   ·   123456789')
        c.setFont('AZ',11)
        c.drawString(42,h-291,f'Vərəq   /   Səhifə {page}   /   {count}')
        if mixed and page==3:
            scan=Image.new('RGB',(1400,800),'#EFE0C4')
            pen=ImageDraw.Draw(scan)
            pen.text((70,200),'SCAN 03  >>',fill='black',font_size=160)
            pen.line((0,0,1400,800),fill='red',width=8)
            c.drawImage(ImageReader(scan),42,88,390,223)
        else:
            for i in range(12):
                c.circle(w*.63+4*i, h*.21, 10+i*h*.01)
        c.showPage()
    c.save()
    return path

if opts.stress:
    path=make(f'size-{opts.stress}',5)
    # Insert legal comments before xref. Object offsets stay unchanged.
    data=path.read_bytes()
    idx=data.index(b'\nxref\n')+1
    tail=data[idx:].split(b'startxref')[0]
    target=opts.stress*1024**2
    offset=target-len(tail)-len(b'startxref\n0000000000\n%%EOF\n')
    pad=b'%'+b'0'*1022+b'\n'
    with path.open('wb') as f:
        f.write(data[:idx])
        for _ in range((offset-idx)//len(pad)):
            f.write(pad)
        f.write(b' '*(offset-f.tell()))
        f.write(tail+b'startxref\n%010d\n' % offset+b'%%EOF\n')
else:
    for name,n in [('Single',1),('Şərq',5),('Even',6),('Mixed',7),('Long',opts.long)]:
        make(name,n,name=='Mixed')
