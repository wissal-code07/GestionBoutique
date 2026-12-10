package boutique.client;

import boutique.modele.Commande;
import boutique.modele.Produit;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

/**
 * Interface d'achat du client (Membre 4).
 * Tous les appels réseau passent par un SwingWorker pour ne pas figer l'interface.
 *
 * Utilise ClientReseau (Membre 3) : connecter(hote, port, nom), lister(), commander(id, qte),
 * mesCommandes(), fermer().
 */
public class FenetreClient extends JFrame {

    private static final String HOTE = "localhost";
    private static final int PORT = 5000;

    private final ClientReseau reseau;

    private final DefaultTableModel modeleProduits = new DefaultTableModel(
            new Object[]{"ID", "Nom", "Prix (DA)", "Stock"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(modeleProduits);
    private final JSpinner spinnerQuantite = new JSpinner(new SpinnerNumberModel(1, 1, 1000, 1));
    private final JButton btnCommander = new JButton("Commander");
    private final JButton btnActualiser = new JButton("Actualiser");
    private final JButton btnMesCommandes = new JButton("Mes commandes");
    private final JLabel statut = new JLabel(" ");

    public FenetreClient(ClientReseau reseau, String nomClient) {
        super("Boutique en ligne - " + nomClient);
        this.reseau = reseau;

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setRowHeight(24);
        table.getTableHeader().setReorderingAllowed(false);

        JPanel bas = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        bas.add(new JLabel("Quantité :"));
        bas.add(spinnerQuantite);
        bas.add(btnCommander);
        bas.add(btnActualiser);
        bas.add(btnMesCommandes);

        JPanel sud = new JPanel(new BorderLayout());
        sud.add(bas, BorderLayout.CENTER);
        statut.setBorder(BorderFactory.createEmptyBorder(0, 10, 8, 10));
        sud.add(statut, BorderLayout.SOUTH);

        setLayout(new BorderLayout());
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(sud, BorderLayout.SOUTH);

        btnCommander.addActionListener(e -> commander());
        btnActualiser.addActionListener(e -> actualiser());
        btnMesCommandes.addActionListener(e -> voirMesCommandes());

        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                reseau.fermer();
                dispose();
                System.exit(0);
            }
        });
        setSize(650, 420);
        setLocationRelativeTo(null);
    }

    // ---------------------------------------------------------------- actions

    private void actualiser() {
        executer(reseau::lister, produits -> {
            modeleProduits.setRowCount(0);
            for (Produit p : produits) {
                modeleProduits.addRow(new Object[]{p.getId(), p.getNom(), p.getPrix(), p.getStock()});
            }
            statut.setText(produits.size() + " produit(s) affiché(s).");
        });
    }

    private void commander() {
        int ligne = table.getSelectedRow();
        if (ligne < 0) {
            JOptionPane.showMessageDialog(this, "Sélectionne d'abord un produit.",
                    "Aucun produit", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        int idProduit = (Integer) modeleProduits.getValueAt(ligne, 0);
        String nomProduit = String.valueOf(modeleProduits.getValueAt(ligne, 1));
        int quantite = (Integer) spinnerQuantite.getValue();

        executer(() -> reseau.commander(idProduit, quantite), idCommande -> {
            statut.setText("Commande n°" + idCommande + " : " + quantite + " x " + nomProduit);
            JOptionPane.showMessageDialog(this,
                    "Commande n°" + idCommande + " enregistrée.",
                    "Succès", JOptionPane.INFORMATION_MESSAGE);
            actualiser(); // le stock a changé
        });
    }

    private void voirMesCommandes() {
        executer(reseau::mesCommandes, commandes -> {
            DefaultTableModel m = new DefaultTableModel(
                    new Object[]{"N° commande", "ID produit", "Quantité"}, 0);
            for (Commande c : commandes) {
                m.addRow(new Object[]{c.getId(), c.getIdProduit(), c.getQuantite()});
            }
            JTable t = new JTable(m);
            t.setEnabled(false);
            JScrollPane sp = new JScrollPane(t);
            sp.setPreferredSize(new Dimension(380, 220));
            JOptionPane.showMessageDialog(this, sp, "Mes commandes", JOptionPane.PLAIN_MESSAGE);
        });
    }

    // ------------------------------------------------- aide : appels réseau

    /** Exécute un appel réseau hors du thread Swing, puis traite le résultat dans le thread Swing. */
    private <T> void executer(Callable<T> tache, Consumer<T> succes) {
        activerBoutons(false);
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return tache.call();
            }

            @Override
            protected void done() {
                activerBoutons(true);
                try {
                    succes.accept(get());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    gererErreur(e.getCause());
                }
            }
        }.execute();
    }

    private void gererErreur(Throwable cause) {
        if (cause instanceof ErreurServeurException) {
            // Réponse ERREUR;message du serveur (stock insuffisant, produit inconnu...)
            statut.setText("Erreur : " + cause.getMessage());
            JOptionPane.showMessageDialog(this, cause.getMessage(),
                    "Refusé par le serveur", JOptionPane.WARNING_MESSAGE);
            actualiser();
        } else if (cause instanceof IOException) {
            statut.setText("Connexion perdue.");
            JOptionPane.showMessageDialog(this,
                    "Connexion au serveur perdue : " + cause.getMessage(),
                    "Erreur réseau", JOptionPane.ERROR_MESSAGE);
            btnCommander.setEnabled(false);
            btnActualiser.setEnabled(false);
            btnMesCommandes.setEnabled(false);
        } else {
            statut.setText("Erreur inattendue.");
            JOptionPane.showMessageDialog(this, String.valueOf(cause),
                    "Erreur", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void activerBoutons(boolean actif) {
        btnCommander.setEnabled(actif);
        btnActualiser.setEnabled(actif);
        btnMesCommandes.setEnabled(actif);
    }

    // ------------------------------------------------------------- lancement

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            String nom = JOptionPane.showInputDialog(null, "Ton nom :", "Connexion",
                    JOptionPane.QUESTION_MESSAGE);
            if (nom == null) {
                return;
            }
            nom = nom.trim();
            if (nom.isEmpty() || nom.contains(";")) {
                JOptionPane.showMessageDialog(null, "Nom invalide (vide ou contenant « ; »).",
                        "Erreur", JOptionPane.ERROR_MESSAGE);
                return;
            }

            final String nomClient = nom;
            final ClientReseau reseau = new ClientReseau();
            new SwingWorker<Void, Void>() {
                @Override
                protected Void doInBackground() throws Exception {
                    reseau.connecter(HOTE, PORT, nomClient);
                    return null;
                }

                @Override
                protected void done() {
                    try {
                        get();
                        FenetreClient f = new FenetreClient(reseau, nomClient);
                        f.setVisible(true);
                        f.actualiser();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    } catch (ExecutionException e) {
                        JOptionPane.showMessageDialog(null,
                                "Impossible de se connecter : " + e.getCause().getMessage(),
                                "Erreur", JOptionPane.ERROR_MESSAGE);
                    }
                }
            }.execute();
        });
    }
}
