package boutique.client;

import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;

/**
 * Interface d'administration : ajouter un produit, modifier un stock, voir toutes les commandes.
 * Se connecte au serveur avec le nom "admin".
 * Responsable : Membre 5.
 *
 * Les appels réseau (ClientReseau) se font dans un SwingWorker.
 * Jours 2-3 : travailler avec de fausses données, brancher ClientReseau au jour 5.
 */
public class FenetreAdmin extends JFrame {

    public FenetreAdmin() {
        super("Boutique - Administration");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout());
        add(new JLabel("TODO Membre 5 : ajout de produit, stock, commandes"), BorderLayout.CENTER);
        setSize(700, 450);
        setLocationRelativeTo(null);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new FenetreAdmin().setVisible(true));
    }
}
