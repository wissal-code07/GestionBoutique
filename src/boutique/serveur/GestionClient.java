package boutique.serveur;

import boutique.modele.GestionStock;

import java.net.Socket;
import java.util.List;

/**
 * Un thread par client connecté : lit les lignes envoyées, répond selon le protocole.
 * Responsable : Membre 2.
 *
 * Utiliser try-with-resources et capturer IOException :
 * un client fermé brutalement ne doit jamais arrêter le serveur.
 */
public class GestionClient implements Runnable {

    private final Socket socket;
    private final GestionStock stock;
    private String nomClient;   // null tant que CONNECTER n'a pas été reçu

    public GestionClient(Socket socket, GestionStock stock) {
        this.socket = socket;
        this.stock = stock;
    }

    @Override
    public void run() {
        // TODO Membre 2 : boucle lecture d'une ligne -> traiter(ligne) -> envoi des lignes de réponse
        throw new UnsupportedOperationException("À faire");
    }

    /**
     * Traite une ligne du protocole et renvoie les lignes de réponse
     * (une seule ligne, ou plusieurs lignes terminées par FIN pour les listes).
     * Toute requête refusée renvoie une seule ligne ERREUR;message.
     * Vérifier le nombre de champs et que les nombres sont valides.
     */
    List<String> traiter(String ligne) {
        // TODO Membre 2
        throw new UnsupportedOperationException("À faire");
    }

    /** Le nom "admin" donne les droits administrateur (non sécurisé, voulu par le dossier). */
    private boolean estAdmin() {
        return "admin".equals(nomClient);
    }
}
