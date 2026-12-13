package boutique.test;

import boutique.modele.Commande;
import boutique.modele.GestionStock;
import boutique.modele.Produit;
import boutique.persistance.Persistance;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;

/**
 * Test T06 : sauvegarde -> relecture -> comparaison.
 * Responsable : Membre 6.
 *
 * Utilise un dossier temporaire : les vrais fichiers produits.txt / commandes.txt ne sont pas touchés.
 * Lancement : java -cp out boutique.test.TestPersistance
 */
public class TestPersistance {

    private static int verifications = 0;
    private static int echecs = 0;

    public static void main(String[] args) throws IOException {
        Path dossier = Files.createTempDirectory("boutique-test");
        Path fProduits = dossier.resolve("produits.txt");
        Path fCommandes = dossier.resolve("commandes.txt");

        // 1. Données de départ
        GestionStock original = new GestionStock();
        int clavier = original.ajouter("Clavier", 2500, 5);
        int souris = original.ajouter("Souris sans fil", 1200, 10);
        original.ajouter("Écran 24 pouces", 30000, 2);   // accents : vérifie l'UTF-8
        original.commander("amine", clavier, 2);
        original.commander("sara", souris, 3);
        original.commander("amine", souris, 1);

        // 2. Sauvegarde puis relecture dans un stock vide
        Persistance persistance = new Persistance(fProduits, fCommandes);
        persistance.sauvegarder(original);
        GestionStock relu = new GestionStock();
        persistance.charger(relu);

        // 3. Comparaison
        comparerProduits(original.lister(), relu.lister());
        comparerCommandes(original.toutesCommandes(), relu.toutesCommandes());

        // 4. Les nouveaux ids continuent après les anciens (pas de doublon)
        verifier("nouvel id produit = 4", relu.ajouter("Casque", 4000, 1) == 4);
        verifier("nouvel id commande = 4", relu.commander("lina", clavier, 1) == 4);

        // 5. Fichiers absents : charger ne fait rien et ne plante pas
        GestionStock vide = new GestionStock();
        new Persistance(dossier.resolve("absent1.txt"), dossier.resolve("absent2.txt")).charger(vide);
        verifier("fichiers absents -> stock vide", vide.lister().isEmpty());

        // 6. Ligne abîmée : elle est ignorée, les autres sont lues
        Files.write(fProduits, List.of("1;Clavier;2500;5", "ligne cassée", "2;Souris;abc;3", "3;Écran;30000;2"),
                StandardCharsets.UTF_8);
        Files.write(fCommandes, List.of(), StandardCharsets.UTF_8);
        GestionStock partiel = new GestionStock();
        persistance.charger(partiel);
        verifier("lignes invalides ignorées (2 produits lus)", partiel.lister().size() == 2);

        // 7. Pas de fichier temporaire oublié
        verifier("pas de .tmp restant", !Files.exists(dossier.resolve("produits.txt.tmp")));

        System.out.println();
        System.out.println(verifications - echecs + " / " + verifications + " vérifications réussies");
        System.out.println(echecs == 0 ? "TEST RÉUSSI" : "TEST ÉCHOUÉ");
    }

    private static void comparerProduits(List<Produit> a, List<Produit> b) {
        a.sort(Comparator.comparingInt(Produit::getId));
        b.sort(Comparator.comparingInt(Produit::getId));
        verifier("même nombre de produits (" + a.size() + ")", a.size() == b.size());
        for (int i = 0; i < Math.min(a.size(), b.size()); i++) {
            Produit x = a.get(i);
            Produit y = b.get(i);
            verifier("produit " + x.getId() + " (" + x.getNom() + ") identique",
                    x.getId() == y.getId() && x.getNom().equals(y.getNom())
                            && x.getPrix() == y.getPrix() && x.getStock() == y.getStock());
        }
    }

    private static void comparerCommandes(List<Commande> a, List<Commande> b) {
        a.sort(Comparator.comparingInt(Commande::getId));
        b.sort(Comparator.comparingInt(Commande::getId));
        verifier("même nombre de commandes (" + a.size() + ")", a.size() == b.size());
        for (int i = 0; i < Math.min(a.size(), b.size()); i++) {
            Commande x = a.get(i);
            Commande y = b.get(i);
            verifier("commande " + x.getId() + " identique",
                    x.getId() == y.getId() && x.getClient().equals(y.getClient())
                            && x.getIdProduit() == y.getIdProduit() && x.getQuantite() == y.getQuantite());
        }
    }

    private static void verifier(String libelle, boolean ok) {
        verifications++;
        if (!ok) {
            echecs++;
        }
        System.out.println((ok ? "[OK]     " : "[ÉCHEC]  ") + libelle);
    }
}
