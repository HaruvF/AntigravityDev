"""Build the same original die-cut medal designs for VectorDrawable and SVG."""
from pathlib import Path
from math import sin, cos, radians
root = Path(__file__).resolve().parents[1]
for name, motif in enumerate([
    'M50 80 Q19 69 34 43 L38 52 Q47 41 45 22 Q64 35 58 50 L65 41 Q80 69 50 80 Z',
    'M38 69 L29 64 L27 44 Q30 26 50 24 Q70 26 73 44 L71 64 L62 69 L60 78 L40 78 Z',
    'M13 48 H87 V55 H13 Z M20 34 H29 V69 H20 Z M31 30 H39 V73 H31 Z M61 30 H69 V73 H61 Z M71 34 H80 V69 H71 Z'
]):
    parts = [
        ('metal','M50 3 L88 22 V51 Q88 78 50 97 Q12 78 12 51 V22 Z'),
        ('dark','M50 10 L82 26 V51 Q82 75 50 90 Q18 75 18 51 V26 Z'),
        ('edge','M50 11 L80 27 L50 17 L20 27 Z M22 55 L50 85 L78 55 L50 89 Z'),
        ('ink','M50 19 L75 30 V54 L50 84 L25 54 V30 Z'),
        ('metal' if name else 'edge',motif)]
    if name == 0:
        parts += [('dark','M50 78 Q34 69 42 53 L45 61 L53 42 Q68 68 50 78 Z'), ('edge','M50 76 Q44 69 54 56 L56 69 Z')]
    if name == 1:
        parts += [('ink','M30 43 L49 53 Q33 68 30 43 Z M70 43 L51 53 Q67 68 70 43 Z M50 56 L45 65 L55 65 Z M42 68 H58 V78 H42 Z'),
                  ('edge','M34 49 L45 54 Q34 58 34 49 Z M66 49 L55 54 Q66 58 66 49 Z M43 69 H46 V77 H43 Z M48 69 H52 V79 H48 Z M54 69 H57 V77 H54 Z'),
                  ('dark','M34 38 L50 28 L66 38 L50 31 L47 46 L46 32 Z')]
    if name == 2:
        parts += [('edge','M50 24 L57 45 H43 Z M50 80 L42 58 H58 Z'),('ink','M22 37 H24 V66 H22 Z M33 33 H35 V70 H33 Z M65 33 H67 V70 H65 Z M76 37 H78 V66 H76 Z')]
    for side in [-1,1]:
        for a in range(6):
            angle=radians(15+a*11)
            x,y=50+side*46*cos(angle),42+51*sin(angle)
            def point(u,v):
                return f'{x+side*(u*cos(angle)-v*sin(angle)):.1f} {y+u*sin(angle)+v*cos(angle):.1f}'
            parts.append(('metal',f'M{point(0,9)} Q{point(9,4)} {point(4,-9)} Q{point(-1,-3)} {point(0,9)} Z'))
            parts.append(('dark',f'M{point(0,9)} L{point(4,-6)} L{point(1,6)} Z'))
    for tier, mid, edge in [('bronze','b3683d','ffaf67'),('silver','91a2b5','e7f5ff'),('gold','d29b28','ffdf62'),('platinum','86afca','20e7ff')]:
        fn=f'medal_{tier}_{name}'
        colors={'dark':'#162537','ink':'#071422','edge':'#'+edge}
        stops=['#ffffff','#'+mid,'#ffffff','#'+mid,'#394655','#'+mid,'#ffffff']
        svg='<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100"><linearGradient id="m" x2="30%" y2="100%">'
        svg+=''.join(f'<stop offset="{i/6:.3f}" stop-color="{c}"/>' for i,c in enumerate(stops))+'</linearGradient>'
        xml='<vector xmlns:android="http://schemas.android.com/apk/res/android" xmlns:aapt="http://schemas.android.com/aapt" android:width="100dp" android:height="100dp" android:viewportWidth="100" android:viewportHeight="100">\n'
        for color,path in parts:
            svg+=f'<path d="{path}" fill="{colors.get(color,"url(#m)")}" stroke="#0c1622" stroke-width=".6"/>'
            xml+=f'<path android:pathData="{path}" android:strokeColor="#0c1622" android:strokeWidth="0.6"'
            if color in colors:
                xml+=f' android:fillColor="{colors[color]}"/>\n'
            else:
                xml+='><aapt:attr name="android:fillColor"><gradient android:startX="16" android:startY="4" android:endX="40" android:endY="92">'
                xml+=''.join(f'<item android:offset="{i/6:.3f}" android:color="{c}"/>' for i,c in enumerate(stops))+'</gradient></aapt:attr></path>\n'
        (root/'app/src/main/res/drawable'/f'{fn}.xml').write_text(xml+'</vector>\n')
        (root/'web/public'/f'{fn}.svg').write_text(svg+'</svg>\n')
