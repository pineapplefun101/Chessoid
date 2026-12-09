import random
import time
import chess
import chess.engine

# Isolated board specifically for full matches
board = chess.Board()
engine = None
board = chess.Board()
engine = None
current_rank = 10
player_color = chess.WHITE

def init_engine(engine_path, skill_level):
    global engine, current_rank
    current_rank = int(skill_level)

    if engine is not None:
        try:
            engine.quit()
        except Exception:
            pass

    engine = chess.engine.SimpleEngine.popen_uci(engine_path)

    # Ranks 1-6 sit at Skill Level 0 (weakened further via blunder chance & depth=1)
    # Ranks 7-20 scale across Stockfish Skill Level 0 -> 20
    if current_rank <= 6:
        sf_skill = 0
    elif current_rank >= 20:
        sf_skill = 20
    else:
        sf_skill = int((current_rank - 7) * 20 / 13)

    engine.configure({
        "UCI_LimitStrength": False,
        "Skill Level": sf_skill
    })

def configure_bot(engine, skill_level: int):
    # Clamp strictly between 1 and 20 (Stockfish accepts 0-20)
    clamped_level = max(1, min(20, int(skill_level)))
    engine.configure({
        "UCI_LimitStrength": False,
        "Skill Level": clamped_level
    })

def set_player_color(color_str):
    global player_color
    player_color = chess.WHITE if color_str == "white" else chess.BLACK


def get_legal_moves(square_name):
    if board.turn != player_color:
        return []
    try:
        square_index = chess.parse_square(square_name)
    except ValueError:
        return []
    return list(dict.fromkeys(
        chess.square_name(move.to_square)
        for move in board.legal_moves
        if move.from_square == square_index
    ))


def is_promotion_move(from_sq, to_sq):
    if board.turn != player_color:
        return False
    try:
        f_idx = chess.parse_square(from_sq)
        t_idx = chess.parse_square(to_sq)
    except ValueError:
        return False
    return any(
        m.from_square == f_idx and m.to_square == t_idx and m.promotion is not None
        for m in board.legal_moves
    )
def make_move(move_uci):
    if board.turn != player_color:
        return False
    try:
        move = chess.Move.from_uci(move_uci)
    except ValueError:
        return False

    if move in board.legal_moves:
        board.push(move)
        return True
    return False


def get_bot_reply():
    if board.is_game_over():
        return "GAME_OVER"
    if board.turn == player_color:
        return "NOT_BOT_TURN"

    start_time = time.monotonic()

    # Beginner blunder injection for Ranks 1-5
    blunder_chances = {1: 0.55, 2: 0.40, 3: 0.28, 4: 0.16, 5: 0.08}
    blunder_prob = blunder_chances.get(current_rank, 0.0)

    if blunder_prob > 0 and random.random() < blunder_prob:
        move = random.choice(list(board.legal_moves))
    else:
        if current_rank <= 3:
            limit = chess.engine.Limit(depth=1)
        elif current_rank <= 6:
            limit = chess.engine.Limit(depth=2)
        elif current_rank <= 10:
            limit = chess.engine.Limit(depth=4, time=0.1)
        elif current_rank <= 15:
            limit = chess.engine.Limit(depth=8, time=0.25)
        else:
            limit = chess.engine.Limit(time=0.5)

        result = engine.play(board, limit)
        move = result.move

    # Enforce a short, natural thinking pause without slowing down deeper ranks
    min_delay = random.uniform(0.45, 0.75)
    elapsed = time.monotonic() - start_time
    if elapsed < min_delay:
        time.sleep(min_delay - elapsed)

    board.push(move)
    return move.uci()

def reset_board():
    global board
    board = chess.Board()

def close_engine():
    global engine
    if engine:
        engine.quit()
        engine = None

def get_game_status():
    outcome = board.outcome()
    if outcome is None:
        return "ONGOING"
    if outcome.winner is True:      # chess.WHITE
        return "WHITE_WINS"
    elif outcome.winner is False:   # chess.BLACK
        return "BLACK_WINS"
    else:
        return "DRAW"

def undo_move(player_color):
    min_moves = 3 if player_color == "black" else 2
    if len(board.move_stack) >= min_moves:
        board.pop()  # Undo bot's reply
        board.pop()  # Undo player's move
        return board.fen()
    return ""

def get_move_history():
    temp_board = chess.Board()
    san_moves = []
    for move in board.move_stack:
        san_moves.append(temp_board.san(move))
        temp_board.push(move)
    return san_moves

def get_fen():
    return board.fen()

def get_uci_history():
    return " ".join(move.uci() for move in board.move_stack)

def restore_from_uci_moves(uci_moves_str):
    board.reset()
    if uci_moves_str and uci_moves_str.strip():
        for uci in uci_moves_str.strip().split(" "):
            if uci:
                board.push(chess.Move.from_uci(uci))
    return board.fen()


