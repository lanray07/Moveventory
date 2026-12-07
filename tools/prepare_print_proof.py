"""Create a single A4 calibration proof from the app's actual exported label PDF."""
from pathlib import Path
import hashlib
import json
import argparse
import pymupdf

ROOT = Path(__file__).resolve().parents[1]
source = ROOT / 'deliverables/qr-labels/sample-pdf-sheets/Moveventory-A4.pdf'
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--out', type=Path, default=ROOT / 'output/pdf/Moveventory-A4-print-proof.pdf')
args = parser.parse_args()
target = args.out.resolve()
if target.exists():
    raise FileExistsError('Proof already exists; preserve printed evidence and choose a new --out path.')
output = target.parent
output.mkdir(parents=True, exist_ok=True)
mm = 72 / 25.4
with pymupdf.open(source) as original, pymupdf.open() as proof:
    assert abs(original[0].rect.width - 210 * mm) < 1
    assert abs(original[0].rect.height - 297 * mm) < 1
    proof.insert_pdf(original, from_page=0, to_page=0)
    page = proof[0]
    # Keep the app's four labels intact. Calibration sits below their bounds.
    page.draw_line((20 * mm, 282 * mm), (120 * mm, 282 * mm), width=.6)
    for x in (20, 70, 120):
        page.draw_line((x * mm, 280 * mm), (x * mm, 284 * mm), width=.6)
    page.insert_text((20 * mm, 289 * mm),
                     '100 mm calibration line | A4 | Print at 100% / Actual size', fontsize=8)
    proof.save(target)
    page.get_pixmap(matrix=pymupdf.Matrix(1.3, 1.3)).save(target.with_suffix('.png'))
report = {'source': source.relative_to(ROOT).as_posix(),
          'source_sha256': hashlib.sha256(source.read_bytes()).hexdigest(),
          'proof_sha256': hashlib.sha256(target.read_bytes()).hexdigest(),
          'pages': 1, 'paper': 'A4', 'calibration_mm': 100,
          'physical_output_confirmed': False, 'physical_qr_scans_confirmed': False}
target.with_suffix('.json').write_text(json.dumps(report, indent=2) + '\n', encoding='utf-8')
print('Prepared one A4 proof; physical measurements and scans require confirmation.')
