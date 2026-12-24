#!/usr/bin/env python3
"""Junta os clipes de `client/dev/SceneFilm` num vídeo só, com a legenda de cada um.

    python3 tools/film.py run/cenas/filme /caminho/video.mp4 [--crf 23]
"""

import subprocess
import sys
import tempfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

FONT = '/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf'


def escape(text):
    return text.replace('\\', '\\\\').replace(':', '\\:').replace("'", '’').replace('%', '\\%').replace(',', '\\,')


def label(clip, out, crf):
    captions = Path(str(clip) + '.legendas')
    marks = [line.split('\t', 1) for line in captions.read_text().splitlines()] if captions.exists() else []
    filters = []
    for index, (frame, text) in enumerate(marks):
        until = int(marks[index + 1][0]) if index + 1 < len(marks) else 10 ** 6
        name, _, rest = text.partition(' · ')
        common = f"fontfile={FONT}:borderw=2:bordercolor=black@0.7:enable='between(n,{frame},{until - 1})'"
        filters.append(f"drawtext=text='{escape(name.upper())}':x=44:y=h-96:fontsize=34:fontcolor=white:{common}")
        filters.append(f"drawtext=text='{escape(rest)}':x=46:y=h-54:fontsize=23:fontcolor=0xFFC46B:{common}")
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', str(clip), '-vf', ','.join(filters) or 'null', '-c:v',
                    'libx264', '-preset', 'medium', '-crf', crf, '-pix_fmt', 'yuv420p', '-threads', '2', str(out)], check=True)


def main():
    folder, target = Path(sys.argv[1]), Path(sys.argv[2])
    crf = sys.argv[sys.argv.index('--crf') + 1] if '--crf' in sys.argv else '23'
    clips = sorted(folder.glob('*.mp4'))
    with tempfile.TemporaryDirectory() as work:
        parts = [Path(work) / clip.name for clip in clips]
        with ThreadPoolExecutor(2) as pool:
            list(pool.map(lambda pair: label(*pair, crf), zip(clips, parts)))
        listing = Path(work) / 'lista.txt'
        listing.write_text(''.join(f"file '{part}'\n" for part in parts))
        subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-f', 'concat', '-safe', '0', '-i', str(listing), '-c', 'copy',
                        '-movflags', '+faststart', str(target)], check=True)
    print(len(clips), 'clipes,', round(target.stat().st_size / 1e6, 1), 'MB')


if __name__ == '__main__':
    main()
