package boutique.modele;

/**
 * Un produit de la boutique.
 * Responsable : Membre 1.
 *
 * Toutes les méthodes qui lisent ou modifient le stock sont synchronized :
 * c'est ce qui empêche la survente quand plusieurs clients achètent en même temps.
 */
public class Produit {

    private final int id;
    private final String nom;
    private final int prix;   // prix entier (par exemple en dinars)
    private int stock;

    public Produit(int id, String nom, int prix, int stock) {
        this.id = id;
        this.nom = nom;
        this.prix = prix;
        this.stock = stock;
    }

    public int getId() {
        return id;
    }

    public String getNom() {
        return nom;
    }

    public int getPrix() {
        return prix;
    }

    public synchronized int getStock() {
        return stock;
    }

    /**
     * Code central donné dans le dossier : la vérification du stock
     * et sa diminution se font sous le même verrou.
     *
     * @return true si l'achat a réussi, false si la quantité est invalide ou le stock insuffisant
     */
    public synchronized boolean acheter(int quantite) {
        if (quantite <= 0 || quantite > stock) {
            return false;
        }
        stock -= quantite;
        return true;
    }

    public synchronized void setStock(int quantite) {
    if (quantite < 0) {
        throw new IllegalArgumentException("Valeur invalide");
    }
    this.stock = quantite;
}
}
