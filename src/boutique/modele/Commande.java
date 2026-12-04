package boutique.modele;

/**
 * Une commande : un client achète une quantité d'un seul produit.
 * Responsable : Membre 1.
 */
public class Commande {

    private final int id;
    private final String client;
    private final int idProduit;
    private final int quantite;

    public Commande(int id, String client, int idProduit, int quantite) {
        this.id = id;
        this.client = client;
        this.idProduit = idProduit;
        this.quantite = quantite;
    }

    public int getId() {
        return id;
    }

    public String getClient() {
        return client;
    }

    public int getIdProduit() {
        return idProduit;
    }

    public int getQuantite() {
        return quantite;
    }
}
