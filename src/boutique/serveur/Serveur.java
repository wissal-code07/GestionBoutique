package boutique.serveur;

import boutique.modele.GestionStock;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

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
     *
     * Cette méthode bloque tant que le serveur tourne.
     */
    public void demarrer(int port) {
        ExecutorService pool = Executors.newCachedThreadPool();
        try (ServerSocket serveur = new ServerSocket()) {
            serveur.setReuseAddress(true);   // permet de redémarrer vite le serveur (démo)
            serveur.bind(new InetSocketAddress(port));
            System.out.println("Serveur démarré sur le port " + port);

            while (!serveur.isClosed()) {
                try {
                    Socket socket = serveur.accept();
                    System.out.println("Connexion de " + socket.getRemoteSocketAddress());
                    pool.submit(new GestionClient(socket, stock));
                } catch (IOException e) {
                    // une connexion ratée ne doit pas arrêter le serveur
                    if (serveur.isClosed()) {
                        break;
                    }
                    System.err.println("Erreur à l'acceptation : " + e.getMessage());
                }
            }
        } catch (IOException e) {
            System.err.println("Impossible de démarrer le serveur sur le port " + port
                    + " : " + e.getMessage());
        } finally {
            pool.shutdown();
        }
    }

    public static void main(String[] args) {
        GestionStock stock = new GestionStock();
        // TODO Membre 6 : charger les données sauvegardées avant de démarrer
        new Serveur(stock).demarrer(PORT);
    }
}