import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.Random;

/**
 * Minesweeper - The classic real-world puzzle game, implemented in pure Java (Swing).
 *
 * Rules:
 *   Left click  -> reveal a cell
 *   Right click -> flag / unflag a cell
 *   Reveal all non-mine cells to win. Click a mine and it's game over.
 *   Numbers show how many mines are in the 8 neighboring cells.
 *
 * Compile:  javac Minesweeper.java
 * Run:      java Minesweeper
 */
public class Minesweeper extends JFrame {

    // ----- Difficulty presets: rows, cols, mines -----
    private enum Difficulty {
        BEGINNER(9, 9, 10),
        INTERMEDIATE(16, 16, 40),
        EXPERT(16, 30, 99);

        final int rows, cols, mines;
        Difficulty(int rows, int cols, int mines) {
            this.rows = rows; this.cols = cols; this.mines = mines;
        }
    }

    private Difficulty difficulty = Difficulty.BEGINNER;
    private BoardPanel boardPanel;
    private JLabel statusLabel;
    private JLabel timerLabel;
    private JLabel mineLabel;
    private Timer gameTimer;
    private int secondsElapsed;

    public Minesweeper() {
        super("Minesweeper");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout());
        buildMenu();
        buildTopPanel();
        startNewGame(difficulty);
        pack();
        setResizable(false);
        setLocationRelativeTo(null);
        setVisible(true);
    }

    private void buildMenu() {
        JMenuBar menuBar = new JMenuBar();
        JMenu gameMenu = new JMenu("Game");

        JMenuItem newGame = new JMenuItem("New Game");
        newGame.addActionListener(e -> startNewGame(difficulty));
        gameMenu.add(newGame);
        gameMenu.addSeparator();

        ButtonGroup group = new ButtonGroup();
        for (Difficulty d : Difficulty.values()) {
            JRadioButtonMenuItem item = new JRadioButtonMenuItem(
                    capitalize(d.name()) + "  (" + d.rows + "x" + d.cols + ", " + d.mines + " mines)");
            item.setSelected(d == difficulty);
            item.addActionListener(e -> {
                difficulty = d;
                startNewGame(d);
            });
            group.add(item);
            gameMenu.add(item);
        }
        menuBar.add(gameMenu);
        setJMenuBar(menuBar);
    }

    private String capitalize(String s) {
        return s.charAt(0) + s.substring(1).toLowerCase();
    }

    private void buildTopPanel() {
        JPanel top = new JPanel(new BorderLayout());
        top.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));

        mineLabel = new JLabel("Mines: 0");
        mineLabel.setFont(new Font("Monospaced", Font.BOLD, 16));

        statusLabel = new JLabel("\uD83D\uDE42", SwingConstants.CENTER); // smiley
        statusLabel.setFont(new Font("Arial", Font.PLAIN, 22));
        statusLabel.setCursor(new Cursor(Cursor.HAND_CURSOR));
        statusLabel.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                startNewGame(difficulty);
            }
        });

        timerLabel = new JLabel("Time: 0");
        timerLabel.setFont(new Font("Monospaced", Font.BOLD, 16));

        top.add(mineLabel, BorderLayout.WEST);
        top.add(statusLabel, BorderLayout.CENTER);
        top.add(timerLabel, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        gameTimer = new Timer(1000, e -> {
            secondsElapsed++;
            timerLabel.setText("Time: " + secondsElapsed);
        });
    }

    private void startNewGame(Difficulty d) {
        this.difficulty = d;
        secondsElapsed = 0;
        timerLabel.setText("Time: 0");
        statusLabel.setText("\uD83D\uDE42");
        gameTimer.stop();

        if (boardPanel != null) remove(boardPanel);
        boardPanel = new BoardPanel(d.rows, d.cols, d.mines);
        add(boardPanel, BorderLayout.CENTER);
        mineLabel.setText("Mines: " + d.mines);
        pack();
        setLocationRelativeTo(null);
    }

    // ================= Board Panel =================
    private class BoardPanel extends JPanel {
        final int rows, cols, totalMines;
        final Cell[][] cells;
        boolean firstClick = true;
        boolean gameOver = false;
        int flagsPlaced = 0;
        int revealedCount = 0;

        BoardPanel(int rows, int cols, int mines) {
            this.rows = rows;
            this.cols = cols;
            this.totalMines = mines;
            this.cells = new Cell[rows][cols];
            setLayout(new GridLayout(rows, cols));
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    Cell cell = new Cell(r, c);
                    cells[r][c] = cell;
                    add(cell);
                }
            }
        }

        void placeMines(int safeRow, int safeCol) {
            Random rand = new Random();
            int placed = 0;
            while (placed < totalMines) {
                int r = rand.nextInt(rows);
                int c = rand.nextInt(cols);
                boolean tooClose = Math.abs(r - safeRow) <= 1 && Math.abs(c - safeCol) <= 1;
                if (!cells[r][c].isMine && !tooClose) {
                    cells[r][c].isMine = true;
                    placed++;
                }
            }
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    cells[r][c].neighborMines = countNeighborMines(r, c);
                }
            }
        }

        int countNeighborMines(int row, int col) {
            int count = 0;
            for (int dr = -1; dr <= 1; dr++) {
                for (int dc = -1; dc <= 1; dc++) {
                    if (dr == 0 && dc == 0) continue;
                    int r = row + dr, c = col + dc;
                    if (inBounds(r, c) && cells[r][c].isMine) count++;
                }
            }
            return count;
        }

        boolean inBounds(int r, int c) {
            return r >= 0 && r < rows && c >= 0 && c < cols;
        }

        void reveal(int row, int col) {
            if (!inBounds(row, col)) return;
            Cell cell = cells[row][col];
            if (cell.revealed || cell.flagged) return;

            cell.revealed = true;
            revealedCount++;
            cell.repaintCell();

            if (cell.isMine) {
                triggerGameOver(cell);
                return;
            }

            if (cell.neighborMines == 0) {
                for (int dr = -1; dr <= 1; dr++) {
                    for (int dc = -1; dc <= 1; dc++) {
                        if (dr == 0 && dc == 0) continue;
                        reveal(row + dr, col + dc);
                    }
                }
            }

            checkWin();
        }

        void chordReveal(int row, int col) {
            Cell cell = cells[row][col];
            if (!cell.revealed || cell.neighborMines == 0) return;
            int flaggedNeighbors = 0;
            for (int dr = -1; dr <= 1; dr++) {
                for (int dc = -1; dc <= 1; dc++) {
                    if (dr == 0 && dc == 0) continue;
                    int r = row + dr, c = col + dc;
                    if (inBounds(r, c) && cells[r][c].flagged) flaggedNeighbors++;
                }
            }
            if (flaggedNeighbors == cell.neighborMines) {
                for (int dr = -1; dr <= 1; dr++) {
                    for (int dc = -1; dc <= 1; dc++) {
                        if (dr == 0 && dc == 0) continue;
                        int r = row + dr, c = col + dc;
                        if (inBounds(r, c) && !cells[r][c].flagged) reveal(r, c);
                    }
                }
            }
        }

        void toggleFlag(int row, int col) {
            Cell cell = cells[row][col];
            if (cell.revealed) return;
            cell.flagged = !cell.flagged;
            flagsPlaced += cell.flagged ? 1 : -1;
            cell.repaintCell();
            mineLabel.setText("Mines: " + (totalMines - flagsPlaced));
        }

        void triggerGameOver(Cell clickedMine) {
            gameOver = true;
            gameTimer.stop();
            statusLabel.setText("\uD83D\uDE35");
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    Cell cell = cells[r][c];
                    if (cell.isMine) cell.revealed = true;
                    cell.repaintCell();
                }
            }
            clickedMine.exploded = true;
            clickedMine.repaintCell();
            JOptionPane.showMessageDialog(Minesweeper.this,
                    "Boom! You hit a mine.\nTime: " + secondsElapsed + "s",
                    "Game Over", JOptionPane.INFORMATION_MESSAGE);
        }

        void checkWin() {
            if (revealedCount == rows * cols - totalMines) {
                gameOver = true;
                gameTimer.stop();
                statusLabel.setText("\uD83D\uDE0E");
                JOptionPane.showMessageDialog(Minesweeper.this,
                        "You cleared the board!\nTime: " + secondsElapsed + "s",
                        "You Win!", JOptionPane.INFORMATION_MESSAGE);
            }
        }

        // ---------- Individual Cell ----------
        class Cell extends JButton {
            final int row, col;
            boolean isMine = false;
            boolean revealed = false;
            boolean flagged = false;
            boolean exploded = false;
            int neighborMines = 0;

            Cell(int row, int col) {
                this.row = row;
                this.col = col;
                setPreferredSize(new Dimension(28, 28));
                setFont(new Font("Arial", Font.BOLD, 14));
                setFocusPainted(false);
                setMargin(new Insets(0, 0, 0, 0));
                addMouseListener(new MouseAdapter() {
                    @Override public void mousePressed(MouseEvent e) {
                        if (gameOver) return;
                        if (SwingUtilities.isLeftMouseButton(e)) {
                            handleLeftClick();
                        } else if (SwingUtilities.isRightMouseButton(e)) {
                            toggleFlag(row, col);
                        }
                    }
                });
                repaintCell();
            }

            void handleLeftClick() {
                if (firstClick) {
                    placeMines(row, col);
                    firstClick = false;
                    gameTimer.start();
                }
                if (revealed) {
                    chordReveal(row, col);
                } else {
                    if (!flagged) reveal(row, col);
                }
            }

            void repaintCell() {
                setEnabled(!revealed);
                if (revealed) {
                    if (isMine) {
                        setText("\uD83D\uDCA3");
                        setBackground(exploded ? Color.RED : new Color(220, 220, 220));
                    } else if (neighborMines > 0) {
                        setText(String.valueOf(neighborMines));
                        setForeground(numberColor(neighborMines));
                        setBackground(new Color(220, 220, 220));
                    } else {
                        setText("");
                        setBackground(new Color(220, 220, 220));
                    }
                    setOpaque(true);
                } else {
                    setText(flagged ? "\uD83D\uDEA9" : "");
                    setBackground(new Color(189, 189, 189));
                    setOpaque(true);
                }
                revalidate();
                repaint();
            }

            Color numberColor(int n) {
                switch (n) {
                    case 1: return Color.BLUE;
                    case 2: return new Color(0, 128, 0);
                    case 3: return Color.RED;
                    case 4: return new Color(0, 0, 128);
                    case 5: return new Color(128, 0, 0);
                    case 6: return new Color(0, 128, 128);
                    case 7: return Color.BLACK;
                    default: return new Color(128, 128, 128);
                }
            }
        }
    }

    // ----- Entry point -----
    public static void main(String[] args) {
        SwingUtilities.invokeLater(Minesweeper::new);
    }
}