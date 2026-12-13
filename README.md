# GestionBoutique

Mini-projet de programmation réseau : une boutique en ligne client/serveur en Java.
Un serveur gère les produits, les stocks et les commandes, et plusieurs clients achètent en même temps.

Technologies : Java (JDK seul), sockets TCP, threads, Swing, fichiers texte.
Périmètre : une commande porte sur un seul produit, sans paiement ni mot de passe.
Le nom `admin` donne les droits administrateur (non sécurisé, voulu).

## Structure

```
src/boutique/
├── modele/        Produit, Commande, GestionStock      (Membre 1)
├── serveur/       Serveur, GestionClient               (Membre 2)
│                  Diffuseur (mises à jour en direct)   (Membre 6)
├── client/        ClientReseau, ErreurServeurException (Membre 3)
│                  FenetreClient                        (Membre 4)
│                  FenetreAdmin                         (Membre 5)
│                  EcouteurServeur, Theme               (Membre 6)
├── persistance/   Persistance                          (Membre 6)
└── test/          TestConcurrence, TestConcurrenceReseau,
                   TestPersistance                      (Membre 6)
```

Chacun ne modifie que ses propres fichiers. Les signatures des méthodes sont fixées :
pour en changer une, prévenir toute l'équipe avant.

## Compiler et lancer

Depuis la racine du dépôt :

```
javac -d out $(find src -name "*.java")
java -cp out boutique.serveur.Serveur
java -cp out boutique.client.FenetreClient
java -cp out boutique.client.FenetreAdmin
java -cp out boutique.test.TestConcurrence
java -cp out boutique.test.TestPersistance
java -cp out boutique.test.TestConcurrenceReseau   # serveur lancé avant
```

Sous Windows (PowerShell), pour compiler :

```
javac -d out (Get-ChildItem -Recurse -Filter *.java src).FullName
```

## Protocole

Une ligne de texte UTF-8 par message, sur TCP, port 5000. Champs séparés par `;`
(les noms ne doivent donc pas contenir de `;`).

| Requête | Qui | Réponse |
|---|---|---|
| `CONNECTER;nom` | Tous | `OK` |
| `LISTER` | Tous | `PRODUIT;id;nom;prix;stock` par produit, puis `FIN` |
| `COMMANDER;idProduit;quantite` | Client | `OK;idCommande` |
| `MES_COMMANDES` | Client | `COMMANDE;id;client;idProduit;quantite` par commande, puis `FIN` |
| `AJOUTER;nom;prix;stock` | Admin | `OK;idProduit` |
| `STOCK;idProduit;nouveauStock` | Admin | `OK` |
| `TOUTES_COMMANDES` | Admin | lignes `COMMANDE`, puis `FIN` |
| `ECOUTER` | Tous | `OK`, puis les annonces `EVT;...` au fil de l'eau |

Toute requête refusée reçoit une seule ligne `ERREUR;message` : produit inconnu,
stock insuffisant, valeur invalide, droits insuffisants ou client non connecté.

### Mises à jour en direct

Chaque fenêtre ouvre une deuxième connexion (`EcouteurServeur`) : `CONNECTER;nom` puis `ECOUTER`.
Le serveur (`Diffuseur`) y envoie une ligne à chaque modification réussie, à toutes les fenêtres :

| Annonce | Quand |
|---|---|
| `EVT;COMMANDE;idCommande;client;idProduit;quantite;stockRestant` | après un `COMMANDER` |
| `EVT;AJOUT;idProduit;nom;prix;stock` | après un `AJOUTER` |
| `EVT;STOCK;idProduit;nouveauStock` | après un `STOCK` |

Les fenêtres rechargent alors leurs données toutes seules (plus besoin de cliquer sur « Actualiser »).

Exemple (C = client, S = serveur) :

```
C: CONNECTER;amine
S: OK
C: LISTER
S: PRODUIT;1;Clavier;2500;5
S: FIN
C: COMMANDER;1;2
S: OK;1
C: COMMANDER;1;10
S: ERREUR;Stock insuffisant
```

Pour tester le serveur à la main : `nc localhost 5000` (ou `telnet localhost 5000`).

## Règles de l'équipe

- Une branche par membre (`membre1-stock`, `membre2-serveur`, …), jamais de travail direct sur `main`.
- Fusion dans `main` par pull request, au moins aux jours 4, 5 et 6.
- Ne pas fusionner un code qui ne compile pas ou qui échoue à son test.
- Chacun corrige ses bugs, et met à jour le statut de ses tests dans le Google Sheet de suivi.

## Planning

| Jour | Objectif |
|---|---|
| 1 | Valider protocole et signatures, créer le dépôt Git |
| 2-3 | Développement en parallèle, interfaces avec de fausses données |
| 4 | LISTER et COMMANDER fonctionnent de bout en bout |
| 5 | Brancher les autres fonctions et la sauvegarde |
| 6 | Tests et corrections |
| 7 | Rapport, diapos, répétition de la démo |

## Preuve à montrer à la soutenance

Avec un stock de 5 et 20 clients qui commandent 1 article en même temps :
5 réussissent, 15 sont refusés et le stock finit à 0 (`TestConcurrence`).
