package boutique.modele;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Les produits et les commandes, partagés par tous les threads du serveur.
 * Responsable : Membre 1.
 *
 * En cas de refus, les méthodes lèvent une IllegalArgumentException dont le message
 * est envoyé tel quel au client dans la ligne ERREUR;message
 * (par exemple "Produit inconnu", "Stock insuffisant", "Valeur invalide").
 */
public class GestionStock {

    private final ConcurrentHashMap<Integer, Produit> produits = new ConcurrentHashMap<>();
    private final CopyOnWriteArrayList<Commande> commandes = new CopyOnWriteArrayList<>();
    private final AtomicInteger prochainIdProduit = new AtomicInteger(1);
    private final AtomicInteger prochainIdCommande = new AtomicInteger(1);

    /** Ajoute un produit et renvoie son id. Requête AJOUTER (admin). */
    public int ajouter(String nom, int prix, int stock) {
    if (nom == null || nom.isBlank() || nom.contains(";") || prix <= 0 || stock < 0) {
        throw new IllegalArgumentException("Valeur invalide");
    }
    int id = prochainIdProduit.getAndIncrement();
    produits.put(id, new Produit(id, nom, prix, stock));
    return id;
    }

    /** Liste tous les produits. Requête LISTER. */
    public List<Produit> lister() {
        return new ArrayList<>(produits.values());
    }

    /**
     * Passe une commande et renvoie son id. Requête COMMANDER.
     * Doit appeler produit.acheter(quantite) : c'est là que se joue l'anti-survente.
     */
    public int commander(String client, int idProduit, int quantite) {
    if (client == null || quantite <= 0) {
        throw new IllegalArgumentException("Valeur invalide");
    }
    Produit produit = produits.get(idProduit);
    if (produit == null) {
        throw new IllegalArgumentException("Produit inconnu");
    }
    if (!produit.acheter(quantite)) {
        throw new IllegalArgumentException("Stock insuffisant");
    }
    int id = prochainIdCommande.getAndIncrement();
    commandes.add(new Commande(id, client, idProduit, quantite));
    return id;
    }

    /** Commandes d'un client. Requête MES_COMMANDES. */
    public List<Commande> commandesDe(String client) {
    List<Commande> resultat = new ArrayList<>();
    for (Commande c : commandes) {
        if (c.getClient().equals(client)) {
            resultat.add(c);
        }
    }
    return resultat;
}

    /** Toutes les commandes. Requête TOUTES_COMMANDES (admin). */
    public List<Commande> toutesCommandes() {
    return new ArrayList<>(commandes);
}

    /**
     * Change l'état d'une commande et la renvoie. Requête STATUT (admin).
     * synchronized : deux annulations en même temps ne remettent le stock qu'une fois.
     */
    public synchronized Commande changerStatut(int idCommande, Commande.Statut statut) {
        for (Commande c : commandes) {
            if (c.getId() == idCommande) {
                if (!c.getStatut().peutDevenir(statut)) {
                    throw new IllegalArgumentException("Changement d'état impossible : la commande est "
                            + c.getStatut().getLibelle().toLowerCase());
                }
                Produit produit = produits.get(c.getIdProduit());
                if (statut == Commande.Statut.ANNULEE && produit != null) {
                    synchronized (produit) {   // même verrou que acheter()
                        produit.setStock(produit.getStock() + c.getQuantite());
                    }
                }
                c.setStatut(statut);
                return c;
            }
        }
        throw new IllegalArgumentException("Commande inconnue");
    }

    /** Change le stock d'un produit. Requête STOCK (admin). */
    public void modifierStock(int idProduit, int nouveauStock) {
    Produit produit = produits.get(idProduit);
    if (produit == null) {
        throw new IllegalArgumentException("Produit inconnu");
    }
    produit.setStock(nouveauStock);
}

    /**
     * Remet en mémoire un produit relu par Persistance, en gardant son id.
     * Le prochain id attribué par ajouter() sera toujours plus grand que tous les ids relus.
     */
    public void restaurerProduit(Produit produit) {
        produits.put(produit.getId(), produit);
        prochainIdProduit.accumulateAndGet(produit.getId() + 1, Math::max);
    }

    /**
     * Remet en mémoire une commande relue par Persistance, en gardant son id.
     * Le prochain id attribué par commander() sera toujours plus grand que tous les ids relus.
     */
    public void restaurerCommande(Commande commande) {
        commandes.add(commande);
        prochainIdCommande.accumulateAndGet(commande.getId() + 1, Math::max);
    }
}
