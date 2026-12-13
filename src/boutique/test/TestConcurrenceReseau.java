package boutique.test;

import boutique.client.ClientReseau;
import boutique.client.ErreurServeurException;
import boutique.modele.Produit;

import java.io.IOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Test T11 (preuve de la soutenance, version réseau) :
 * 20 clients connectés par socket commandent 1 article en même temps, stock de 5.
 * Résultat attendu : 5 OK, 15 ERREUR, stock final à 0.
 * Responsable : Membre 6.
 *
 * Le serveur doit déjà tourner (java -cp out boutique.serveur.Serveur).
 * Lancement : java -cp out boutique.test.TestConcurrenceReseau [hote] [port]
 */
public class TestConcurrenceReseau {

    public static void main(String[] args) throws InterruptedException {
        final String hote = args.length > 0 ? args[0] : "localhost";
        final int port = args.length > 1 ? Integer.parseInt(args[1]) : 5000;
        final int stockInitial = 5;
        final int nbClients = 20;

        // 1. L'admin crée un produit neuf avec un stock de 5
        int idProduit;
        ClientReseau admin = new ClientReseau();
        try {
            admin.connecter(hote, port, "admin");
            idProduit = admin.ajouter("Produit test concurrence", 1000, stockInitial);
            System.out.println("Produit " + idProduit + " créé avec un stock de " + stockInitial);
        } catch (IOException e) {
            System.err.println("Serveur injoignable sur " + hote + ":" + port
                    + " : lancer d'abord boutique.serveur.Serveur (" + e.getMessage() + ")");
            return;
        } catch (ErreurServeurException e) {
            System.err.println("Le serveur a refusé la création du produit : " + e.getMessage());
            admin.fermer();
            return;
        }

        // 2. 20 clients se connectent, puis commandent tous au même moment
        AtomicInteger reussis = new AtomicInteger();
        AtomicInteger refuses = new AtomicInteger();
        AtomicInteger problemesReseau = new AtomicInteger();
        CountDownLatch prets = new CountDownLatch(nbClients);
        CountDownLatch depart = new CountDownLatch(1);
        Thread[] threads = new Thread[nbClients];

        for (int i = 0; i < nbClients; i++) {
            final String nom = "client" + (i + 1);
            threads[i] = new Thread(() -> {
                ClientReseau client = new ClientReseau();
                try {
                    client.connecter(hote, port, nom);
                    prets.countDown();
                    depart.await();   // tous partent ensemble
                    int idCommande = client.commander(idProduit, 1);
                    reussis.incrementAndGet();
                    System.out.println(nom + " : OK;" + idCommande);
                } catch (ErreurServeurException e) {
                    refuses.incrementAndGet();
                    System.out.println(nom + " : ERREUR;" + e.getMessage());
                } catch (IOException e) {
                    problemesReseau.incrementAndGet();
                    prets.countDown();
                    System.err.println(nom + " : problème réseau (" + e.getMessage() + ")");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    client.fermer();
                }
            });
            threads[i].start();
        }

        prets.await();
        depart.countDown();
        for (Thread t : threads) {
            t.join();
        }

        // 3. Relire le stock final par le réseau
        int stockFinal = -1;
        try {
            for (Produit p : admin.lister()) {
                if (p.getId() == idProduit) {
                    stockFinal = p.getStock();
                }
            }
        } catch (IOException | ErreurServeurException e) {
            System.err.println("Impossible de relire le stock : " + e.getMessage());
        } finally {
            admin.fermer();
        }

        System.out.println();
        System.out.println("Réussis : " + reussis.get() + " (attendu " + stockInitial + ")");
        System.out.println("Refusés : " + refuses.get() + " (attendu " + (nbClients - stockInitial) + ")");
        if (problemesReseau.get() > 0) {
            System.out.println("Problèmes réseau : " + problemesReseau.get());
        }
        System.out.println("Stock final : " + stockFinal + " (attendu 0)");

        boolean ok = reussis.get() == stockInitial
                && refuses.get() == nbClients - stockInitial
                && problemesReseau.get() == 0
                && stockFinal == 0;
        System.out.println(ok ? "TEST RÉUSSI" : "TEST ÉCHOUÉ");
    }
}
