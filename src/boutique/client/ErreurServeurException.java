package boutique.client;

/**
 * Levée par ClientReseau quand le serveur répond ERREUR;message.
 * getMessage() renvoie le message du serveur, à afficher dans les fenêtres.
 * Responsable : Membre 3.
 */
public class ErreurServeurException extends Exception {

    public ErreurServeurException(String message) {
        super(message);
    }
}
