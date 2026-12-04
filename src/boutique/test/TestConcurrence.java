package boutique.test;

import boutique.modele.GestionStock;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Preuve de la soutenance : stock de 5, 20 clients commandent 1 article en même temps.
 * Résultat attendu : 5 OK, 15 refusés, stock final à 0.
 * Responsable : Membre 6.
 *
 * Cette version teste GestionStock directement (test T01).
 * TODO Membre 6 : faire aussi une version qui passe par le réseau avec 20 ClientReseau (test T11).
 */
public class TestConcurrence {

    public static void main(String[] args) throws InterruptedException {
        final int stockInitial = 5;
        final int nbClients = 20;

        GestionStock stock = new GestionStock();
        int idProduit = stock.ajouter("Clavier", 2500, stockInitial);

        AtomicInteger reussis = new AtomicInteger();
        AtomicInteger refuses = new AtomicInteger();
        CountDownLatch depart = new CountDownLatch(1);
        Thread[] threads = new Thread[nbClients];

        for (int i = 0; i < nbClients; i++) {
            final String client = "client" + (i + 1);
            threads[i] = new Thread(() -> {
                try {
                    depart.await();   // tous les threads partent au même moment
                    stock.commander(client, idProduit, 1);
                    reussis.incrementAndGet();
                } catch (IllegalArgumentException e) {
                    refuses.incrementAndGet();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
            threads[i].start();
        }

        depart.countDown();
        for (Thread t : threads) {
            t.join();
        }

        int stockFinal = stock.lister().get(0).getStock();
        System.out.println("Réussis : " + reussis.get() + " (attendu " + stockInitial + ")");
        System.out.println("Refusés : " + refuses.get() + " (attendu " + (nbClients - stockInitial) + ")");
        System.out.println("Stock final : " + stockFinal + " (attendu 0)");

        boolean ok = reussis.get() == stockInitial
                && refuses.get() == nbClients - stockInitial
                && stockFinal == 0;
        System.out.println(ok ? "TEST RÉUSSI" : "TEST ÉCHOUÉ");
    }
}
