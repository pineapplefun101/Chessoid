import chess
import chess.engine

# Isolated board specifically for full matches
board = chess.Board()
engine = None

def init_engine(binary_path, elo):
    global engine
    # Close any existing engine ghost processes
    if engine is not None:
        engine.quit()

    # Boot up the Stockfish binary
    engine = chess.engine.SimpleEngine.popen_uci(binary_path)


def configure_bot(engine, skill_level: int):
    # Clamp strictly between 1 and 20 (Stockfish accepts 0-20)
    clamped_level = max(1, min(20, int(skill_level)))
    engine.configure({
        "UCI_LimitStrength": False,
        "Skill Level": clamped_level
    })

def get_legal_moves(square_name):
    square_index = chess.parse_square(square_name)
    legal_destinations = []
    for move in board.legal_moves:
        if move.from_square == square_index:
            legal_destinations.append(chess.square_name(move.to_square))
    return legal_destinations

def make_move(move_uci):
    move = chess.Move.from_uci(move_uci)
    if move in board.legal_moves:
        board.push(move)
        return True
    return False

def get_bot_reply():
    if not engine or board.is_game_over():
        return "GAME_OVER"

    # Give the engine 0.5 seconds to think.
    # At lower Elos, it instantly finds bad moves. At high Elos, it needs time.
    result = engine.play(board, chess.engine.Limit(time=0.5))

    # Push the bot's chosen move to our internal board
    board.push(result.move)
    return result.move.uci()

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


