import chess
import sqlite3
import random

# Create a persistent board instance to track the game state
board = chess.Board()

def get_legal_moves(square_name):
    """
    Given a starting square (e.g., 'e2'), returns a list of legal destination squares.
    """
    square_index = chess.parse_square(square_name)
    legal_moves = []

    for move in board.legal_moves:
        if move.from_square == square_index:
            legal_moves.append(chess.square_name(move.to_square))

    return legal_moves

def get_fen():
    """Returns the current board state as a FEN string to feed to Stockfish."""
    return board.fen()

def make_move(move_uci):
    move = chess.Move.from_uci(move_uci)
    if move in board.legal_moves:
        board.push(move)
        return True
    return False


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
    rand_id = random.randint(1, max_id)

    row = None
    # Try target +-50 first; widen to +-200 if the Elo band is sparse
    for tol in (tolerance, 200):
        min_elo = target_elo - tol
        max_elo = target_elo + tol

        # Scan forward from a random rowid (avoids slow full-table ORDER BY RANDOM())
        cursor.execute(
            "SELECT FEN, Moves, Rating FROM puzzles WHERE rowid >= ? AND Rating BETWEEN ? AND ? LIMIT 1",
            (rand_id, min_elo, max_elo)
        )
        row = cursor.fetchone()

        # Wrap around to the start of the table if nothing matched past rand_id
        if row is None:
            cursor.execute(
                "SELECT FEN, Moves, Rating FROM puzzles WHERE rowid < ? AND Rating BETWEEN ? AND ? LIMIT 1",
                (rand_id, min_elo, max_elo)
            )
            row = cursor.fetchone()

        if row is not None:
            break

    conn.close()

    if row:
        fen, moves_str, rating = row
        board.set_fen(fen)
        current_solution = moves_str.split(' ')
        return f"{fen}|{rating}"

    return ""

def check_puzzle_move(move_uci):
    global current_solution

    if not current_solution:
        return "SOLVED"

    expected_move = current_solution[0]

    if move_uci == expected_move:
        # 1. Player made the right move. Update internal board and remove from solution list.
        board.push(chess.Move.from_uci(move_uci))
        current_solution.pop(0)

        # 2. If the puzzle has a bot reply, apply it instantly and return it to Kotlin
        if current_solution:
            bot_reply_uci = current_solution[0]
            board.push(chess.Move.from_uci(bot_reply_uci))
            current_solution.pop(0)
            return f"CORRECT:{bot_reply_uci}"
        else:
            return "SOLVED"
    else:
        return "WRONG"


def pop_hint_move():
    global current_solution
    if not current_solution:
        return "DONE"

    # Grab the next move in the solution sequence
    move_uci = current_solution.pop(0)
    board.push(chess.Move.from_uci(move_uci))

    # Check if that was the last move required
    if not current_solution:
        return f"LAST:{move_uci}"
    else:
        return f"MOVE:{move_uci}"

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

