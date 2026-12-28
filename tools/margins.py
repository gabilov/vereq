"""Synthetic off-centre PDF for the reader. Run with ReportLab and DejaVu Serif."""
from pathlib import Path
import sys
from reportlab.pdfgen.canvas import Canvas
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
font = sys.argv[1] if len(sys.argv)>1 else '/usr/share/fonts/truetype/dejavu/DejaVuSerif.ttf'
pdfmetrics.registerFont(TTFont('Reader',font))
Path("fixtures").mkdir(exist_ok=True)
c=Canvas("fixtures/Margins.pdf", pagesize=(660,840),invariant=1)
for i,title in enumerate(['Pəncərə önündə','Səhər işığı','Köhnə məktub','İlk yağış','Son səhifə'],1):
    c.setFillColor('#875433')
    c.setFont('Reader',10)
    c.drawString(87,752,'Q I S A   H E K A Y Ə L Ə R        /        %02d'%i)
    c.setFillColor('#322822')
    c.setFont('Reader',27)
    c.drawString(87,706,title)
    c.setFont('Reader',15)
    lines=['Günəş hələ damların arxasında idi. Həyətdə',
           'nar ağacının yarpaqları yavaşca tərpənirdi.',
           'Nənəm iki stəkan çay süzüb birini pəncərə',
           'önünə qoydu. Kitabımı açdım. Vərəqlərin',
           'arasından balaca, sarı bir çiçək düşdü.',
           '', '— Bu çiçək buraya necə düşüb, nənə?',
           '', 'Gülümsədi. Çiçəyi ovcuna alıb uzun müddət',
           'baxdı. Sonra kitabı əlimdən alıb ilk səhifəni',
           'açdı. Orada incə xətlə bir tarix yazılmışdı.',
           '', 'O səhər kitabı oxumağa vaxtımız olmadı.',
           'Nənəm danışdı, mən qulaq asdım. Çayımız',
           'soyuyanda günəş artıq həyəti isidirdi.']
    for n,line in enumerate(lines): c.drawString(87,659-24*n,line)
    c.showPage()
c.save()
