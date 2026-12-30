"""Optional standard-chess differential checks. Requires python-chess."""
from pathlib import Path
import sys, subprocess,random
classes=Path(sys.argv[1]) if len(sys.argv)>1 else Path('build/chess')
import chess
rng=random.Random(28662)
rows=[]
for i in range(90):
    pos=chess.Board()
    for turn in range(200):
        moves=list(pos.legal_moves)
        rows.append((pos.fen(en_passant='fen'),','.join(sorted(m.uci() for m in moves))+'|'+' '.join(pos.fen().split()[:4])+'|'+str((1 if not pos.turn else 2) if pos.is_checkmate() else 3 if pos.is_stalemate() else 4 if pos.is_insufficient_material() else 6 if pos.halfmove_clock>=100 else 0)))
        if not moves or pos.is_insufficient_material(): break
        pos.push(rng.choice(moves))
p=subprocess.run(['java','-Xmx300m','-cp',str(classes),'dev.sinistergears.ChessCheck','batch'],input=''.join(row[0]+'\n' for row in rows),text=True,capture_output=True,check=True)
results=p.stdout.splitlines()
assert len(rows)==len(results)
for (fen,ref),actual in zip(rows,results):assert ref==actual,(fen,ref,actual)
print('Chess crosscheck OK',len(rows),'positions, all legal moves, repetition keys, outcomes vs python-chess',chess.__version__)
