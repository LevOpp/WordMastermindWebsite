import javax.swing.*;
import java.awt.*;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.List;


public class Main {



    // white -> yellow -> green -> gray -> back to white
    private static final Color[] COLORS = {
            Color.WHITE,
            new Color(255, 215, 0),
            new Color(106, 170, 100),
            new Color(170, 170, 170)
    };

    private static List<String> answers;
    private static Set<String> allowedGuesses;
    private static String secretWord;

    public static void main(String[] args) {

        // Load words and pick the answer before building the window
        answers = loadWords("Answers.txt");
        allowedGuesses = new HashSet<>(loadWords("Guesses.txt"));
        allowedGuesses.addAll(answers); // so every answer is also a valid guess

        secretWord = answers.get(new Random().nextInt(answers.size()));
        //System.out.println("Secret word: " + secretWord); // remove once you're done testing

        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("Word Mastermind");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setSize(500, 800);
            frame.setLocationRelativeTo(null);
            frame.setLayout(new BorderLayout());

            Font bigFont = new Font("Arial", Font.PLAIN, 24);

            // 5 drop slots, each sitting above a hangman-style line
            JPanel linesPanel = new JPanel(new GridLayout(1, 5, 20, 0));
            linesPanel.setBorder(BorderFactory.createEmptyBorder(20, 25, 20, 25));
            JLabel[] slots = new JLabel[5];

            for (int i = 0; i < 5; i++) {
                JPanel blank = new JPanel(new BorderLayout());
                blank.setPreferredSize(new Dimension(60, 70));
                blank.setBorder(BorderFactory.createMatteBorder(0, 0, 4, 0, Color.BLACK));

                JLabel slot = new JLabel("", SwingConstants.CENTER);
                slot.setFont(new Font("Arial", Font.BOLD, 32));
                makeDropSlot(slot);
                slots[i] = slot;
                blank.add(slot, BorderLayout.CENTER);

                linesPanel.add(blank);
            }

            // 10 numbered text boxes, with a column of submit buttons beside them
            JPanel boxesPanel = new JPanel(new GridLayout(10, 1, 0, 10));
            boxesPanel.setBorder(BorderFactory.createEmptyBorder(10, 15, 15, 5));

            JPanel submitPanel = new JPanel(new GridLayout(10, 1, 0, 10));
            submitPanel.setBorder(BorderFactory.createEmptyBorder(10, 5, 15, 15));

            JTextField[] fields = new JTextField[10];
            JButton[] submitButtons = new JButton[10];

            for (int i = 0; i < 10; i++) {
                // Numbered text box
                JPanel row = new JPanel(new BorderLayout(10, 0));

                JLabel number = new JLabel((i + 1) + ".");
                number.setFont(bigFont);
                number.setPreferredSize(new Dimension(50, 40));
                row.add(number, BorderLayout.WEST);

                JTextField field = new JTextField();
                field.setFont(bigFont);
                field.setDropTarget(null);     // letters can't be dropped into the text boxes
                field.setEditable(i == 0);     // only the first box starts editable
                fields[i] = field;
                row.add(field, BorderLayout.CENTER);
                boxesPanel.add(row);

                // Submit button (only enabled on the active row)
                JPanel cell = new JPanel(new GridBagLayout());
                JButton submit = new JButton("Submit");
                submit.setFont(new Font("Arial", Font.PLAIN, 14));
                submit.setEnabled(i == 0);     // only the first button starts active
                submitButtons[i] = submit;
                cell.add(submit);
                submitPanel.add(cell);

                final int index = i;
                submit.addActionListener(e -> {
                    String guess = fields[index].getText().trim().toLowerCase();

                    // Must be exactly 5 letters
                    if (guess.length() != 5 || !guess.matches("[a-z]+")) {
                        JOptionPane.showMessageDialog(frame, "Enter a 5-letter word.",
                                "Invalid guess", JOptionPane.WARNING_MESSAGE);
                        return;
                    }

                    // Must be in the guesses file
                    if (!allowedGuesses.contains(guess)) {
                        JOptionPane.showMessageDialog(frame, "Not in the word list.",
                                "Invalid guess", JOptionPane.WARNING_MESSAGE);
                        return;
                    }

                    // Lock this guess and swap the button for a "PRESSED" label
                    // Lock this guess and swap the button for the result label
                    fields[index].setEditable(false);
                    cell.removeAll();
                    JLabel pressed = new JLabel(evaluateGuess(guess, secretWord));
                    pressed.setFont(new Font("Arial", Font.BOLD, 16));
                    cell.add(pressed);
                    cell.revalidate();
                    cell.repaint();

                    // Correct word: lock everything and show a message
                    if (guess.equals(secretWord)) {
                        for (int j = 0; j < fields.length; j++) {
                            fields[j].setEditable(false);
                            submitButtons[j].setEnabled(false);
                        }

                        // Fill the top slots with the answer and lock them
                        for (int j = 0; j < slots.length; j++) {
                            slots[j].setText(String.valueOf(secretWord.charAt(j)).toUpperCase());
                            slots[j].putClientProperty("locked", true);
                        }

                        JOptionPane.showMessageDialog(frame,
                                "You guessed it! The word was " + secretWord.toUpperCase() + ".",
                                "You win!", JOptionPane.INFORMATION_MESSAGE);
                        return;
                    }

                    // Wrong word: unlock the next row
                    if (index + 1 < fields.length) {
                        fields[index + 1].setEditable(true);
                        submitButtons[index + 1].setEnabled(true);
                        fields[index + 1].requestFocusInWindow();
                    } else {
                        // Out of guesses
                        JOptionPane.showMessageDialog(frame,
                                "Out of guesses! The word was " + secretWord.toUpperCase() + ".",
                                "Game over", JOptionPane.INFORMATION_MESSAGE);
                    }
                });
            }

            // Boxes on the left half, submit column on the right half
            JPanel submitWrap = new JPanel(new BorderLayout());
            submitWrap.add(submitPanel, BorderLayout.WEST);

            JPanel halfWidth = new JPanel(new GridBagLayout());
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.gridx = 0;
            gbc.gridy = 0;
            gbc.weightx = 0.5;
            gbc.weighty = 1.0;
            gbc.fill = GridBagConstraints.BOTH;
            halfWidth.add(boxesPanel, gbc);
            gbc.gridx = 1;
            halfWidth.add(submitWrap, gbc);

            // Letter tray under the text boxes: A-Z in 2 rows of 13
            JPanel lettersPanel = new JPanel(new GridLayout(2, 13, 4, 4));
            lettersPanel.setBorder(BorderFactory.createEmptyBorder(10, 15, 15, 15));
            lettersPanel.setPreferredSize(new Dimension(0, 110));
            for (char c = 'A'; c <= 'Z'; c++) {
                lettersPanel.add(makeLetterTile(c));
            }

            JPanel center = new JPanel(new BorderLayout());
            center.add(halfWidth, BorderLayout.CENTER);
            center.add(lettersPanel, BorderLayout.SOUTH);

            frame.add(linesPanel, BorderLayout.NORTH);
            frame.add(center, BorderLayout.CENTER);

            frame.setVisible(true);
        });
    }

    // Reads one word per line, trimmed and lowercased, skipping blank lines
    private static List<String> loadWords(String fileName) {
        try {
            List<String> words = new ArrayList<>();
            for (String line : Files.readAllLines(Path.of(fileName))) {
                String word = line.trim().toLowerCase();
                if (!word.isEmpty()) {
                    words.add(word);
                }
            }
            return words;
        } catch (IOException e) {
            throw new RuntimeException("Could not read " + fileName, e);
        }
    }

    // A draggable letter that cycles colors when clicked
    private static JLabel makeLetterTile(char letter) {
        JLabel tile = new JLabel(String.valueOf(letter), SwingConstants.CENTER);
        tile.setFont(new Font("Arial", Font.BOLD, 18));
        tile.setOpaque(true);
        tile.setBackground(COLORS[0]);
        tile.setBorder(BorderFactory.createLineBorder(Color.DARK_GRAY));

        // Drag support: copies the letter so it stays in the tray
        tile.setTransferHandler(new TransferHandler() {
            @Override
            public int getSourceActions(JComponent c) {
                return COPY;
            }

            @Override
            protected Transferable createTransferable(JComponent c) {
                return new StringSelection(((JLabel) c).getText());
            }
        });

        final int[] state = {0};
        final Point[] pressPoint = {null};
        final boolean[] dragging = {false};

        MouseAdapter handler = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                pressPoint[0] = e.getPoint();
                dragging[0] = false;
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                // Only start a drag after moving a few pixels
                if (!dragging[0] && pressPoint[0] != null
                        && e.getPoint().distance(pressPoint[0]) > 5) {
                    dragging[0] = true;
                    JComponent c = (JComponent) e.getSource();
                    c.getTransferHandler().exportAsDrag(c, e, TransferHandler.COPY);
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                // Released without dragging = a click
                if (!dragging[0]) {
                    state[0] = (state[0] + 1) % COLORS.length;
                    tile.setBackground(COLORS[state[0]]);
                }
                pressPoint[0] = null;
            }
        };

        tile.addMouseListener(handler);
        tile.addMouseMotionListener(handler);

        return tile;
    }

    private static boolean isLocked(JLabel slot) {
        return Boolean.TRUE.equals(slot.getClientProperty("locked"));
    }

    private static void makeDropSlot(JLabel slot) {
        slot.setTransferHandler(new TransferHandler() {
            @Override
            public boolean canImport(TransferSupport support) {
                return !isLocked(slot)
                        && support.isDataFlavorSupported(DataFlavor.stringFlavor);
            }

            @Override
            public boolean importData(TransferSupport support) {
                if (!canImport(support)) return false;
                try {
                    String s = (String) support.getTransferable()
                            .getTransferData(DataFlavor.stringFlavor);
                    slot.setText(s);
                    return true;
                } catch (Exception ex) {
                    return false;
                }
            }
        });

        slot.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent e) {
                if (!isLocked(slot)) {
                    slot.setText("");
                }
            }
        });
    }
    // Builds the text shown next to a submitted guess. You fill this in.
    private static String evaluateGuess(String guess, String answer) {
        String ret = "";
        int stars = 0;
        int circles = 0;
        for(int i = 0; i < answer.length() && i < guess.length(); i++){
            if(answer.contains(guess.charAt(i) + "")){
                if(guess.charAt(i) == answer.charAt(i)){
                    stars++;
                }
                else{
                    circles++;
                }
            }
        }
        for(int i = 0; i < stars; i++){
            ret = ret + "*";
        }
        for(int i = 0; i < circles; i++){
            ret = ret + "o";
        }
        if(ret.equals("")) {
            return "X";
        }
        return ret;
    }


}
