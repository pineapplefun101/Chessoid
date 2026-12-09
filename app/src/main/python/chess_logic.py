import chess
import sqlite3
import random

# Create a persistent board instance to track the game state
board = chess.Board()

def get_legal_moves(square_name):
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
    try:
        move = chess.Move.from_uci(move_uci)
    except ValueError:
        return False
    if move in board.legal_moves:
        board.push(move)
        return True
    return False

def get_fen():
    """Returns the current board state as a FEN string to feed to Stockfish."""
    return board.fen()


def get_test_puzzle(db_path):
    """Connects to the SQLite DB and fetches one puzzle to verify it works."""
    conn = sqlite3.connect(db_path)
    cursor = conn.cursor()

    # Grab the first puzzle we find
    cursor.execute("SELECT Rating, FEN, Moves FROM puzzles LIMIT 1")
    row = cursor.fetchone()
    conn.close()

    if row:
        return f"Success! Rating: {row[0]}, FEN: {row[1]}"
    return "Database is empty or missing."


# Store the solution for the current puzzle
current_solution = []

def load_random_puzzle(db_path):
    global current_solution
    conn = sqlite3.connect(db_path)
    cursor = conn.cursor()

    # Get the max row ID to randomly select a puzzle in O(1) time
    cursor.execute("SELECT MAX(rowid) FROM puzzles")
    max_id = cursor.fetchone()[0]

    rand_id = random.randint(1, max_id)
    cursor.execute("SELECT FEN, Moves FROM puzzles WHERE rowid = ?", (rand_id,))
    row = cursor.fetchone()
    conn.close()

    if row:
        fen = row[0]
        # Moves are stored as space-separated strings (e.g., "e2e4 e7e5")
        moves = row[1].split(' ')

        # Crucial: Sync the python-chess engine to this puzzle's starting position
        board.set_fen(fen)
        current_solution = moves

        return fen
    return ""

def load_puzzle_by_elo(db_path, target_elo, tolerance=50):
    global current_solution
    conn = sqlite3.connect(db_path)
    cursor = conn.cursor()

    cursor.execute("SELECT MAX(rowid) FROM puzzles")
    max_id = cursor.fetchone()[0]

    for _ in range(5):
        rand_id = random.randint(1, max_id)
        row = None

        # Try target +-50 first; widen to +-200 if the Elo band is sparse
        for tol in (tolerance, 200):
            min_elo = target_elo - tol
            max_elo = target_elo + tol

            cursor.execute(
                "SELECT FEN, Moves, Rating FROM puzzles WHERE rowid >= ? AND Rating BETWEEN ? AND ? LIMIT 1",
                (rand_id, min_elo, max_elo)
            )
            row = cursor.fetchone()

            if row is None:
                cursor.execute(
                    "SELECT FEN, Moves, Rating FROM puzzles WHERE rowid < ? AND Rating BETWEEN ? AND ? LIMIT 1",
                    (rand_id, min_elo, max_elo)
                )
                row = cursor.fetchone()

            if row is not None:
                break

        if not row:
            continue

        fen, moves_str, rating = row
        moves = [m for m in moves_str.strip().split(' ') if m]
        if len(moves) < 2:
            continue

        board.set_fen(fen)

        # Play moves[0] (the opponent's blunder) so the player starts on moves[1]
        setup_move = chess.Move.from_uci(moves.pop(0))
        if setup_move not in board.legal_moves:
            continue
        board.push(setup_move)

        if board.is_game_over():
            continue

        current_solution = moves
        conn.close()
        return f"{board.fen()}|{rating}"

    conn.close()
    return ""


def check_puzzle_move(move_uci):
    global current_solution

    if not current_solution:
        return f"SOLVED|{board.fen()}"

    expected_move = current_solution[0]

    is_match = (move_uci == expected_move)

    if is_match:
        board.push(chess.Move.from_uci(expected_move))
        current_solution.pop(0)
        fen_after_player = board.fen()

        if current_solution:
            bot_reply_uci = current_solution.pop(0)
            board.push(chess.Move.from_uci(bot_reply_uci))
            fen_after_reply = board.fen()
            return f"CORRECT|{fen_after_player}|{fen_after_reply}"
        else:
            return f"SOLVED|{fen_after_player}"
    else:
        return "WRONG"


def pop_hint_move():
    global current_solution
    if not current_solution:
        return "DONE"

    # Play the player's next solution move
    player_move = current_solution.pop(0)
    board.push(chess.Move.from_uci(player_move))
    fen_after_player = board.fen()

    if not current_solution:
        return f"LAST|{fen_after_player}"

    # Auto-play the opponent's reply so it stays the player's turn
    bot_reply = current_solution.pop(0)
    board.push(chess.Move.from_uci(bot_reply))
    fen_after_reply = board.fen()
    return f"MOVE|{fen_after_player}|{fen_after_reply}"
def get_puzzle_move_history(starting_fen):
    """Returns SAN moves played so far in the current puzzle."""
    temp_board = chess.Board(starting_fen)
    san_moves = []
    for move in board.move_stack:
        san_moves.append(temp_board.san(move))
        temp_board.push(move)
    return san_moves

def get_replay_fens(starting_fen, move_history_str):
    """Rebuilds every board state (FEN) from move 0 to the ending position."""
    temp_board = chess.Board(starting_fen) if starting_fen else chess.Board()
    fens = [temp_board.fen()]

    if move_history_str and move_history_str.strip():
        for san in move_history_str.strip().split(" "):
            if not san:
                continue
            try:
                temp_board.push_san(san)
                fens.append(temp_board.fen())
            except ValueError:
                break

    return fens

def apply_uci_move(fen, uci_move):
    """Applies a UCI move (e.g., 'd2d4') to a FEN and returns the updated FEN."""
    temp_board = chess.Board(fen) if fen else chess.Board()
    try:
        move = chess.Move.from_uci(uci_move)
        if move in temp_board.legal_moves:
            temp_board.push(move)
            return temp_board.fen()
    except ValueError:
        pass
    return ""

def get_legal_moves_for_fen(fen, square_name):
    """Returns legal destination squares for a piece given a FEN string."""
    temp_board = chess.Board(fen) if fen else chess.Board()
    try:
        square_index = chess.parse_square(square_name)
    except ValueError:
        return []

    return [
        chess.square_name(move.to_square)
        for move in temp_board.legal_moves
        if move.from_square == square_index
    ]

def get_remaining_solution():
    return " ".join(current_solution)

def restore_puzzle_state(fen, remaining_moves_str):
    global current_solution
    board.set_fen(fen)
    current_solution = [m for m in remaining_moves_str.strip().split(" ") if m]
    return board.fen()