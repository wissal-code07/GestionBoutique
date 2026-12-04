package boutique.client;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;

/**
 * Interface d'achat : tableau des produits, bouton Commander, mes commandes.
 * Responsable : Membre 4.
 *
 * Les appels réseau (ClientReseau) se font dans un SwingWorker,
 * sinon la fenêtre se fige pendant l'attente du serveur.
 * Jours 2-3 : travailler avec de fausses données, brancher ClientReseau au jour 4.
 */
public class FenetreClient extends JFrame {

    private final DefaultTableModel modeleProduits =
            new DefaultTableModel(new Object[]{"Id", "Nom", "Prix", "Stock"}, 0);

    public FenetreClient() {
        super("Boutique - Client");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout());
        add(new JScrollPane(new JTable(modeleProduits)), BorderLayout.CENTER);
        add(new JButton("Commander"), BorderLayout.SOUTH);
        // TODO Membre 4 : connexion avec un nom, quantité, bouton Mes commandes, messages d'erreur
        setSize(600, 400);
        setLocationRelativeTo(null);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new FenetreClient().setVisible(true));
    }
}
