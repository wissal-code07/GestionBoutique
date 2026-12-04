package boutique.persistance;

import boutique.modele.GestionStock;

import java.io.IOException;

/**
 * Sauvegarde et relecture des produits et des commandes dans des fichiers texte.
 * Responsable : Membre 6.
 *
 * sauvegarder est synchronized et écrit d'abord dans un fichier temporaire,
 * puis remplace l'ancien fichier : une coupure ne laisse jamais un fichier à moitié écrit.
 */
public class Persistance {

    public static final String FICHIER_PRODUITS = "produits.txt";
    public static final String FICHIER_COMMANDES = "commandes.txt";

    /** Relit les fichiers et remplit le stock. Ne fait rien si les fichiers n'existent pas encore. */
    public void charger(GestionStock stock) throws IOException {
        // TODO Membre 6
        throw new UnsupportedOperationException("À faire");
    }

    /** Écrit tous les produits et toutes les commandes. */
    public synchronized void sauvegarder(GestionStock stock) throws IOException {
        // TODO Membre 6
        throw new UnsupportedOperationException("À faire");
    }
}
