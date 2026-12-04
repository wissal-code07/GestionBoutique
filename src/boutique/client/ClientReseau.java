package boutique.client;

import boutique.modele.Commande;
import boutique.modele.Produit;

import java.io.IOException;
import java.util.List;

/**
 * Envoie les requêtes au serveur et lit les réponses : une méthode Java par requête.
 * Responsable : Membre 3.
 *
 * Les méthodes sont synchronized : une seule requête à la fois par connexion,
 * sinon les réponses se mélangent.
 * IOException = problème réseau ; ErreurServeurException = le serveur a répondu ERREUR.
 */
public class ClientReseau {

    /** Ouvre la connexion et envoie CONNECTER;nom. */
    public synchronized void connecter(String hote, int port, String nom)
            throws IOException, ErreurServeurException {
        // TODO Membre 3
        throw new UnsupportedOperationException("À faire");
    }

    /** LISTER */
    public synchronized List<Produit> lister() throws IOException, ErreurServeurException {
        // TODO Membre 3
        throw new UnsupportedOperationException("À faire");
    }

    /** COMMANDER;idProduit;quantite -> renvoie l'id de la commande. */
    public synchronized int commander(int idProduit, int quantite)
            throws IOException, ErreurServeurException {
        // TODO Membre 3
        throw new UnsupportedOperationException("À faire");
    }

    /** MES_COMMANDES */
    public synchronized List<Commande> mesCommandes() throws IOException, ErreurServeurException {
        // TODO Membre 3
        throw new UnsupportedOperationException("À faire");
    }

    /** AJOUTER;nom;prix;stock (admin) -> renvoie l'id du produit. */
    public synchronized int ajouter(String nom, int prix, int stock)
            throws IOException, ErreurServeurException {
        // TODO Membre 3
        throw new UnsupportedOperationException("À faire");
    }

    /** STOCK;idProduit;nouveauStock (admin) */
    public synchronized void modifierStock(int idProduit, int nouveauStock)
            throws IOException, ErreurServeurException {
        // TODO Membre 3
        throw new UnsupportedOperationException("À faire");
    }

    /** TOUTES_COMMANDES (admin) */
    public synchronized List<Commande> toutesCommandes() throws IOException, ErreurServeurException {
        // TODO Membre 3
        throw new UnsupportedOperationException("À faire");
    }

    /** Ferme la connexion. */
    public synchronized void fermer() {
        // TODO Membre 3
    }
}
