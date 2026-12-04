package boutique.serveur;

import boutique.modele.GestionStock;

/**
 * Accepte les connexions et crée un thread GestionClient par client.
 * Responsable : Membre 2.
 *
 * Lancement : java -cp out boutique.serveur.Serveur
 */
public class Serveur {

    public static final int PORT = 5000;

    private final GestionStock stock;

    public Serveur(GestionStock stock) {
        this.stock = stock;
    }

    /**
     * Ouvre un ServerSocket sur le port, puis pour chaque connexion acceptée,
     * soumet un new GestionClient(socket, stock) à un ExecutorService
     * créé avec Executors.newCachedThreadPool().
     */
    public void demarrer(int port) {
        // TODO Membre 2
        throw new UnsupportedOperationException("À faire");
    }

    public static void main(String[] args) {
        GestionStock stock = new GestionStock();
        // TODO Membre 6 : charger les données sauvegardées avant de démarrer
        new Serveur(stock).demarrer(PORT);
    }
}
