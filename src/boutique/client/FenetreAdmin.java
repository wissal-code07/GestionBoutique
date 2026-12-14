package boutique.client;

import boutique.modele.Commande;
import boutique.modele.Produit;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.RowFilter;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.plaf.FontUIResource;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableRowSorter;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.io.IOException;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Interface d'administration : accueil, produits (nouveau / modifier dans une
 * fenêtre flottante)
 * et liste des commandes. Se connecte au serveur avec le nom "admin".
 * Responsable : Membre 5.
 *
 * Tous les appels réseau (ClientReseau) se font dans un SwingWorker pour ne pas
 * figer la fenêtre.
 */
public class FenetreAdmin extends JFrame {

    private static final long serialVersionUID = 2L;

    // ----- apparence : appliquée une seule fois, avant la création des composants
    // -----
    static {
        Theme.installer();   // thème sombre commun (voir Theme.java)
    }

    private static final String HOTE_DEFAUT = "localhost";
    private static final int PORT_DEFAUT = 5000;
    private static final String NOM_ADMIN = "admin";
    private static final int SEUIL_STOCK_FAIBLE = 5;

    // ----- palette -----
    // (noms d'origine conservés, valeurs reprises du thème sombre de Theme.java)
    private static final Color BLEU_FONCE = Theme.TEXTE;          // textes principaux
    private static final Color BLEU = Theme.ROSE;                 // accent
    private static final Color BLEU_SURVOL = Theme.ROSE_FONCE;
    private static final Color FOND = Theme.CARTE;
    private static final Color LIGNE_PAIRE = new Color(0x1B171E);
    private static final Color BORDURE = Theme.BORDURE;
    private static final Color VERT = Theme.VERT;
    private static final Color ROUGE = Theme.ROUGE;
    private static final Color ORANGE = Theme.ORANGE;
    private static final Color GRIS = Theme.TEXTE_DOUX;
    private static final Color VIOLET = Theme.VIOLET;
    private static final Color BLEU_STAT = Theme.BLEU;

    private static final DecimalFormat FORMAT_NOMBRE = creerFormat();

    private final transient ClientReseau reseau = new ClientReseau();
    // Membre 6 : deuxième connexion qui reçoit les mises à jour en direct (EVT;...)
    private final transient EcouteurServeur ecouteur = new EcouteurServeur();
    private transient Timer rafraichissementDirect;
    private boolean enDirect = false;
    // tableau de bord (affichage uniquement)
    private final Theme.Barres graphiqueStock = new Theme.Barres();
    private final JPanel listeDernieres = new JPanel();
    private final Theme.Pilule piluleDirect = new Theme.Pilule("Hors ligne", Theme.TEXTE_PALE);
    private final Map<Integer, String> nomsProduits = new HashMap<>();

    // ----- navigation -----
    private final Bouton boutonNavAccueil = creerBoutonMenu("Accueil", Pictogramme.ACCUEIL);
    private final Bouton boutonNavProduits = creerBoutonMenu("Produits et stock", Pictogramme.PRODUITS);
    private final Bouton boutonNavCommandes = creerBoutonMenu("Commandes", Pictogramme.COMMANDES);
    private final Bouton boutonDeconnexion = new Bouton("Se déconnecter", Theme.SURFACE, Theme.SURFACE_SURVOL,
            Theme.ROUGE, Theme.alpha(Theme.ROUGE, 110));
    private final CardLayout pagesLayout = new CardLayout();
    private final JPanel pages = new JPanel(pagesLayout);
    private final JLabel puce = new JLabel("\u25CF");
    private final JLabel texteConnexion = new JLabel("Hors ligne");

    // ----- accueil -----
    private final Bouton boutonConnexion = new Bouton("Se connecter", BLEU, BLEU_SURVOL,
            Theme.ROSE_TEXTE, null);
    private final JLabel valeurProduits = new JLabel("0");
    private final JLabel valeurStock = new JLabel("0");
    private final JLabel valeurFaible = new JLabel("0");
    private final JLabel valeurCommandes = new JLabel("0");
    private final Bouton actionNouveau = creerBoutonSecondaire("Nouveau produit", Pictogramme.PLUS);
    private final Bouton actionProduits = creerBoutonSecondaire("Gérer les produits", Pictogramme.PRODUITS);
    private final Bouton actionCommandes = creerBoutonSecondaire("Voir les commandes", Pictogramme.COMMANDES);

    // ----- produits -----
    private final DefaultTableModel modeleProduits = creerModele(
            new String[] { "Id", "Nom", "Prix", "Stock" },
            new Class<?>[] { Integer.class, String.class, Integer.class, Integer.class });
    private final JTable tableProduits = new JTable(modeleProduits);
    private final TableRowSorter<DefaultTableModel> triProduits = new TableRowSorter<>(modeleProduits);
    private final JTextField rechercheProduit = new ChampIndice("Rechercher un produit...", 18);
    private final JLabel resumeProduits = new JLabel(" ");
    private final Bouton boutonActualiserProduits = creerBoutonSecondaire("Actualiser", Pictogramme.ACTUALISER);
    private final Bouton boutonNouveau = creerBoutonPrincipal("Nouveau", Pictogramme.PLUS);
    private final Bouton boutonModifier = creerBoutonSecondaire("Modifier", Pictogramme.MODIFIER);

    // ----- commandes -----
    private final DefaultTableModel modeleCommandes = creerModele(
            new String[] { "N° commande", "Client", "Produit", "Quantité", "État" },
            new Class<?>[] { Integer.class, String.class, String.class, Integer.class, String.class });
    private final JTable tableCommandes = new JTable(modeleCommandes);
    private final TableRowSorter<DefaultTableModel> triCommandes = new TableRowSorter<>(modeleCommandes);
    private final JTextField rechercheCommande = new ChampIndice("Rechercher une commande...", 18);
    private final JLabel resumeCommandes = new JLabel(" ");
    private final Bouton boutonActualiserCommandes = creerBoutonSecondaire("Actualiser", Pictogramme.ACTUALISER);

    private final Bouton boutonConfirmer = creerBoutonPrincipal("Confirmer", Pictogramme.VALIDER);
    private final Bouton boutonLivrer = creerBoutonSecondaire("Livrer", Pictogramme.VALIDER);
    private final Bouton boutonAnnuler = creerBoutonSecondaire("Annuler la commande", Pictogramme.MODIFIER);
    private final Map<Integer, Commande.Statut> statutsCommandes = new HashMap<>();

    // ----- barre d'état -----
    private final JLabel etat = new JLabel(" ");
    private final JLabel signal = new JLabel();
    private boolean verificationEnCours = false;

    private final String hoteServeur;
    private final int portServeur;

    private boolean connecte = false;
    private int idProduitChoisi = -1;
    private transient Window dialogueOuvert = null;

    public FenetreAdmin() {
        this(HOTE_DEFAUT, PORT_DEFAUT);
    }

    /**
     * Ouvre la fenêtre hors ligne ; la connexion au serveur se fait avec le bouton
     * « Se connecter ».
     */
    public FenetreAdmin(String hote, int port) {
        super("Boutique - Administration");
        this.hoteServeur = hote;
        this.portServeur = port;
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setContentPane(new Theme.Fond(new BorderLayout()));

        pages.setOpaque(false);
        pages.add(construireAccueil(), "accueil");
        pages.add(construireOngletProduits(), "produits");
        pages.add(construireOngletCommandes(), "commandes");

        add(construireMenu(), BorderLayout.WEST);
        add(pages, BorderLayout.CENTER);

        add(construireBasDePage(), BorderLayout.SOUTH);

        configurerTable(tableProduits, triProduits);
        configurerTable(tableCommandes, triCommandes);
        ajouterEcouteurRecherche(rechercheProduit, () -> triProduits.setRowFilter(texteFiltre(rechercheProduit, 1)));
        ajouterEcouteurRecherche(rechercheCommande,
                () -> triCommandes.setRowFilter(texteFiltre(rechercheCommande, 0, 1, 2, 4)));

        tableProduits.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                mettreAJourSelection();
            }
        });
        tableProduits.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && connecte && idProduitChoisi >= 0) {
                    ouvrirDialogueProduit(true);
                }
            }
        });

        boutonNavAccueil.addActionListener(e -> afficherPage("accueil"));
        boutonNavProduits.addActionListener(e -> afficherPage("produits"));
        boutonNavCommandes.addActionListener(e -> afficherPage("commandes"));
        actionProduits.addActionListener(e -> afficherPage("produits"));
        actionCommandes.addActionListener(e -> afficherPage("commandes"));
        actionNouveau.addActionListener(e -> ouvrirDialogueProduit(false));
        boutonNouveau.addActionListener(e -> ouvrirDialogueProduit(false));
        boutonModifier.addActionListener(e -> ouvrirDialogueProduit(true));
        boutonConnexion.addActionListener(e -> connecter());
        boutonDeconnexion.addActionListener(e -> actionDeconnexion());
        boutonActualiserProduits.addActionListener(e -> actualiserProduits());
        boutonActualiserCommandes.addActionListener(e -> actualiserCommandes());
        tableCommandes.getSelectionModel().addListSelectionListener(e -> mettreAJourBoutonsStatut());
        boutonConfirmer.addActionListener(e -> changerStatut(Commande.Statut.CONFIRMEE));
        boutonLivrer.addActionListener(e -> changerStatut(Commande.Statut.LIVREE));
        boutonAnnuler.addActionListener(e -> changerStatut(Commande.Statut.ANNULEE));
        mettreAJourBoutonsStatut();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                ecouteur.arreter();
                reseau.fermer();
            }
        });

        afficherPage("accueil");
        definirConnexion(false);
        mettreAJourSelection();
        setSize(1260, 800);
        setMinimumSize(new Dimension(1100, 720));
        setLocationRelativeTo(null);

        // pas de connexion automatique : l'utilisateur clique sur « Se connecter »
        etat.setText("Non connecté. Cliquez sur « Se connecter ».");
    }

    // =====================================================================
    // Construction de l'interface
    // =====================================================================

    /** Bas de fenêtre : dernier message d'état. */
    private JPanel construireBasDePage() {
        etat.setForeground(GRIS);
        JPanel barre = new JPanel(new BorderLayout(10, 0));
        barre.setOpaque(false);
        barre.setBorder(BorderFactory.createEmptyBorder(2, 30, 10, 26));
        barre.add(etat, BorderLayout.CENTER);

        signal.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        signal.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                verifierConnexion(true);
            }
        });
        mettreAJourSignal();
        barre.add(signal, BorderLayout.EAST);

        // vérification automatique : le serveur est-il toujours joignable ?
        Timer surveillance = new Timer(10000, e -> verifierConnexion(false));
        surveillance.start();
        return barre;
    }

    private JPanel construireMenu() {
        Theme.Carte menu = new Theme.Carte(null, 24);
        menu.fondHaut = new Color(0x18131B);
        menu.fondBas = Theme.PANNEAU;
        menu.setLayout(new BoxLayout(menu, BoxLayout.Y_AXIS));
        menu.setBorder(BorderFactory.createEmptyBorder(24, 16, 18, 16));
        menu.setPreferredSize(new Dimension(232, 0));

        JLabel titre = new JLabel("Boutique");
        titre.setIcon(new Theme.Pictogramme(Theme.Pictogramme.BOITE, 24, Theme.ROSE));
        titre.setIconTextGap(10);
        titre.setForeground(Theme.TEXTE);
        titre.setFont(titre.getFont().deriveFont(Font.BOLD, 21f));
        JLabel sousTitre = new JLabel("Espace administrateur");
        sousTitre.setForeground(Theme.TEXTE_PALE);
        sousTitre.setBorder(BorderFactory.createEmptyBorder(4, 34, 0, 0));
        titre.setAlignmentX(Component.LEFT_ALIGNMENT);
        sousTitre.setAlignmentX(Component.LEFT_ALIGNMENT);
        menu.add(titre);
        menu.add(sousTitre);
        menu.add(Box.createVerticalStrut(28));

        menu.add(boutonNavAccueil);
        menu.add(Box.createVerticalStrut(6));
        menu.add(boutonNavProduits);
        menu.add(Box.createVerticalStrut(6));
        menu.add(boutonNavCommandes);
        menu.add(Box.createVerticalGlue());

        JPanel badge = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        badge.setOpaque(false);
        badge.setAlignmentX(Component.LEFT_ALIGNMENT);
        puce.setFont(puce.getFont().deriveFont(16f));
        texteConnexion.setForeground(Theme.TEXTE_DOUX);
        badge.add(puce);
        badge.add(texteConnexion);
        badge.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        menu.add(badge);
        menu.add(Box.createVerticalStrut(10));

        boutonConnexion.setIcone(Pictogramme.CONNEXION, Theme.ROSE_TEXTE);
        boutonConnexion.setAlignmentX(Component.LEFT_ALIGNMENT);
        boutonConnexion.setHorizontalAlignment(SwingConstants.LEFT);
        boutonConnexion.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        boutonConnexion.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        menu.add(boutonConnexion);
        menu.add(Box.createVerticalStrut(8));

        boutonDeconnexion.setIcone(Pictogramme.DECONNEXION, Theme.ROUGE);
        boutonDeconnexion.setAlignmentX(Component.LEFT_ALIGNMENT);
        boutonDeconnexion.setHorizontalAlignment(SwingConstants.LEFT);
        boutonDeconnexion.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        boutonDeconnexion.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        menu.add(boutonDeconnexion);
        JPanel marge = new JPanel(new BorderLayout());   // le menu flotte comme une carte
        marge.setOpaque(false);
        marge.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 0));
        marge.add(menu);
        return marge;
    }

    private Bouton creerBoutonMenu(String texte, Pictogramme icone) {
        Bouton b = new Bouton(texte, null, Theme.SURFACE, Theme.TEXTE_DOUX, null);
        b.menu = true;
        b.setIcone(icone, Theme.TEXTE_DOUX);
        b.setAlignmentX(Component.LEFT_ALIGNMENT);
        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        b.setBorder(BorderFactory.createEmptyBorder(9, 12, 9, 12));
        return b;
    }

    private Bouton creerBoutonPrincipal(String texte, Pictogramme icone) {
        Bouton b = new Bouton(texte, BLEU, BLEU_SURVOL, Theme.ROSE_TEXTE, null);
        b.principal = true;
        b.setIcone(icone, Theme.ROSE_TEXTE);
        b.setFont(b.getFont().deriveFont(Font.BOLD));
        return b;
    }

    private Bouton creerBoutonSecondaire(String texte, Pictogramme icone) {
        Bouton b = new Bouton(texte, Theme.SURFACE, Theme.SURFACE_SURVOL, Theme.TEXTE, Theme.BORDURE_FORTE);
        b.setIcone(icone, BLEU);
        return b;
    }

    private void afficherPage(String nom) {
        pagesLayout.show(pages, nom);
        boutonNavAccueil.setActif("accueil".equals(nom));
        boutonNavProduits.setActif("produits".equals(nom));
        boutonNavCommandes.setActif("commandes".equals(nom));
    }

    // ----- accueil -----

    private JPanel construireAccueil() {
        JPanel boite = new JPanel();
        boite.setLayout(new BoxLayout(boite, BoxLayout.Y_AXIS));
        boite.setOpaque(false);

        JLabel titre = Theme.titreAccueil("Bienvenue, ", "administrateur", 28f);
        JLabel sousTitre = new JLabel("Voici l'état de votre boutique en temps réel.");
        sousTitre.setForeground(GRIS);
        JPanel entete = new JPanel(new BorderLayout());
        entete.setOpaque(false);
        JPanel textes = new JPanel(new GridLayout(2, 1, 0, 2));
        textes.setOpaque(false);
        textes.add(titre);
        textes.add(sousTitre);
        entete.add(textes, BorderLayout.WEST);
        JPanel profil = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 8));
        profil.setOpaque(false);
        profil.add(piluleDirect);
        profil.add(new Theme.Avatar("admin", 38));
        JPanel nomProfil = new JPanel(new GridLayout(2, 1));
        nomProfil.setOpaque(false);
        nomProfil.add(Theme.texte("Administrateur", 13f, true, Theme.TEXTE));
        nomProfil.add(Theme.texte("admin@boutique", 11.5f, false, Theme.TEXTE_PALE));
        profil.add(nomProfil);
        entete.add(profil, BorderLayout.EAST);
        entete.setAlignmentX(Component.LEFT_ALIGNMENT);
        entete.setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));
        boite.add(entete);
        boite.add(Box.createVerticalStrut(20));

        boite.add(construireStats());
        boite.add(Box.createVerticalStrut(16));

        // ligne du milieu : actions rapides + dernières commandes
        Theme.Carte carteActions = new Theme.Carte(new BorderLayout(0, 12), 20);
        carteActions.setBorder(BorderFactory.createEmptyBorder(18, 20, 20, 20));
        JPanel enteteActions = new JPanel(new GridLayout(2, 1, 0, 2));
        enteteActions.setOpaque(false);
        JLabel titreActions = Theme.texte("Actions rapides", 15f, true, Theme.TEXTE);
        titreActions.setIcon(new Theme.Pictogramme(Theme.Pictogramme.ETINCELLE, 15, Theme.ROSE));
        titreActions.setIconTextGap(8);
        enteteActions.add(titreActions);
        enteteActions.add(Theme.texte("Gérez le catalogue et suivez les ventes.", 12.5f, false, Theme.TEXTE_DOUX));
        carteActions.add(enteteActions, BorderLayout.NORTH);
        JPanel actions = new JPanel(new GridLayout(3, 1, 0, 10));
        actions.setOpaque(false);
        actionNouveau.principal = true;
        actionNouveau.setIcone(Pictogramme.PLUS, Theme.ROSE_TEXTE);
        actionNouveau.setForeground(Theme.ROSE_TEXTE);
        for (Bouton b : new Bouton[] { actionNouveau, actionProduits, actionCommandes }) {
            b.setBorder(BorderFactory.createEmptyBorder(10, 16, 10, 16));
            b.setFont(b.getFont().deriveFont(Font.BOLD, 13.5f));
            actions.add(b);
        }
        carteActions.add(actions, BorderLayout.CENTER);

        Theme.Carte carteDernieres = new Theme.Carte(new BorderLayout(0, 10), 20);
        carteDernieres.setBorder(BorderFactory.createEmptyBorder(18, 20, 14, 20));
        JPanel enteteDernieres = new JPanel(new BorderLayout());
        enteteDernieres.setOpaque(false);
        enteteDernieres.add(Theme.texte("Dernières commandes", 15f, true, Theme.TEXTE), BorderLayout.WEST);
        enteteDernieres.add(new Theme.Pilule("En direct", Theme.ROSE), BorderLayout.EAST);
        carteDernieres.add(enteteDernieres, BorderLayout.NORTH);
        listeDernieres.setOpaque(false);
        listeDernieres.setLayout(new BoxLayout(listeDernieres, BoxLayout.Y_AXIS));
        carteDernieres.add(listeDernieres, BorderLayout.CENTER);
        remplirDernieres(new ArrayList<>());

        JPanel milieu = new JPanel(new GridBagLayout());
        milieu.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.fill = GridBagConstraints.BOTH;
        g.weighty = 1;
        g.weightx = 0.38;
        g.insets = new Insets(0, 0, 0, 16);
        milieu.add(carteActions, g);
        g.weightx = 0.62;
        g.insets = new Insets(0, 0, 0, 0);
        milieu.add(carteDernieres, g);
        milieu.setAlignmentX(Component.LEFT_ALIGNMENT);
        milieu.setPreferredSize(new Dimension(0, 232));
        milieu.setMaximumSize(new Dimension(Integer.MAX_VALUE, 232));
        boite.add(milieu);

        // graphique du stock par produit (prend la place restante)
        Theme.Carte carteGraphique = new Theme.Carte(new BorderLayout(0, 6), 20);
        carteGraphique.setBorder(BorderFactory.createEmptyBorder(18, 20, 12, 20));
        JPanel enteteGraphique = new JPanel(new BorderLayout());
        enteteGraphique.setOpaque(false);
        enteteGraphique.add(Theme.texte("Stock par produit", 15f, true, Theme.TEXTE), BorderLayout.WEST);
        enteteGraphique.add(Theme.texte("Survolez une barre pour la mettre en avant", 12f, false,
                Theme.TEXTE_PALE), BorderLayout.EAST);
        carteGraphique.add(enteteGraphique, BorderLayout.NORTH);
        carteGraphique.add(graphiqueStock, BorderLayout.CENTER);

        JPanel accueil = new JPanel(new BorderLayout(0, 16));
        accueil.setOpaque(false);
        accueil.setBorder(BorderFactory.createEmptyBorder(22, 26, 12, 26));
        accueil.add(boite, BorderLayout.NORTH);
        accueil.add(carteGraphique, BorderLayout.CENTER);
        return accueil;
    }

    private JLabel titreSection(String texte) {
        JLabel l = new JLabel(texte);
        l.setFont(l.getFont().deriveFont(Font.BOLD, 15f));
        l.setForeground(BLEU_FONCE);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private JPanel construireStats() {
        JPanel ligne = new JPanel(new GridLayout(1, 4, 16, 0));
        ligne.setOpaque(false);
        ligne.setAlignmentX(Component.LEFT_ALIGNMENT);
        ligne.add(creerStat("Produits", valeurProduits, BLEU));
        ligne.add(creerStat("Stock total", valeurStock, BLEU_STAT));
        ligne.add(creerStat("Stock faible", valeurFaible, ORANGE));
        ligne.add(creerStat("Commandes", valeurCommandes, VIOLET));
        ligne.setMaximumSize(new Dimension(Integer.MAX_VALUE, ligne.getPreferredSize().height));
        return ligne;
    }

    private JPanel creerStat(String libelle, JLabel valeur, Color couleur) {
        Theme.Carte carte = new Theme.Carte(new BorderLayout(0, 8), 20);
        carte.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));
        JLabel nom = new JLabel(libelle, new Theme.Puce(couleur), SwingConstants.LEFT);
        nom.setIconTextGap(8);
        nom.setForeground(GRIS);
        valeur.setFont(valeur.getFont().deriveFont(Font.BOLD, 30f));
        valeur.setForeground(BLEU_FONCE);
        carte.add(nom, BorderLayout.NORTH);
        carte.add(valeur, BorderLayout.CENTER);
        return carte;
    }

    // ----- produits -----

    private JPanel construireOngletProduits() {
        JPanel panneau = new JPanel(new BorderLayout(0, 10));
        panneau.setBorder(BorderFactory.createEmptyBorder(22, 26, 12, 26));
        panneau.setOpaque(false);

        JPanel haut = new JPanel(new BorderLayout(12, 0));
        haut.setOpaque(false);
        JPanel gauche = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        gauche.setOpaque(false);
        gauche.add(creerChampRecherche(rechercheProduit));
        gauche.add(boutonActualiserProduits);
        JPanel droite = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        droite.setOpaque(false);
        droite.add(boutonModifier);
        droite.add(boutonNouveau);
        haut.add(gauche, BorderLayout.WEST);
        haut.add(droite, BorderLayout.EAST);

        resumeProduits.setForeground(GRIS);
        panneau.add(titrePage("Produits et stock", haut), BorderLayout.NORTH);
        panneau.add(envelopperTable(tableProduits), BorderLayout.CENTER);
        panneau.add(resumeProduits, BorderLayout.SOUTH);
        return panneau;
    }

    // ----- commandes -----

    private JPanel construireOngletCommandes() {
        JPanel panneau = new JPanel(new BorderLayout(0, 10));
        panneau.setBorder(BorderFactory.createEmptyBorder(22, 26, 12, 26));
        panneau.setOpaque(false);

        JPanel haut = new JPanel(new BorderLayout(12, 0));
        haut.setOpaque(false);
        JPanel gauche = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        gauche.setOpaque(false);
        gauche.add(creerChampRecherche(rechercheCommande));
        gauche.add(boutonActualiserCommandes);
        haut.add(gauche, BorderLayout.WEST);

        resumeCommandes.setForeground(GRIS);
        panneau.add(titrePage("Commandes", haut), BorderLayout.NORTH);
        panneau.add(envelopperTable(tableCommandes), BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        actions.add(boutonConfirmer);
        actions.add(boutonLivrer);
        actions.add(boutonAnnuler);
        JPanel bas = new JPanel(new BorderLayout(0, 8));
        bas.setOpaque(false);
        bas.add(actions, BorderLayout.NORTH);
        bas.add(resumeCommandes, BorderLayout.SOUTH);
        panneau.add(bas, BorderLayout.SOUTH);
        return panneau;
    }

    private JPanel titrePage(String titre, JComponent barreOutils) {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setOpaque(false);
        JLabel l = new JLabel(titre);
        l.setFont(l.getFont().deriveFont(Font.BOLD, 26f));
        l.setForeground(BLEU_FONCE);
        p.add(l, BorderLayout.NORTH);
        p.add(barreOutils, BorderLayout.CENTER);
        return p;
    }

    /** Champ de recherche avec une loupe à gauche. */
    private JPanel creerChampRecherche(JTextField champ) {
        return Theme.enveloppeRecherche(champ, 300);
    }

    private JScrollPane envelopperTable(JTable table) {
        return Theme.defilant(table, true);
    }

    // =====================================================================
    // Fenêtres flottantes
    // =====================================================================

    /**
     * Fenêtre flottante "Nouveau produit" ou "Modifier le produit".
     * Le serveur ne permet de modifier que le stock : nom et prix sont donc en
     * lecture seule.
     */
    private void ouvrirDialogueProduit(boolean edition) {
        if (!connecte || (edition && idProduitChoisi < 0)) {
            return;
        }
        final int idEdite = idProduitChoisi;
        String nomInitial = "";
        int prixInitial = 100;
        int stockInitial = 1;
        if (edition) {
            int ligne = indexModeleProduit(idEdite);
            if (ligne < 0) {
                return;
            }
            nomInitial = (String) modeleProduits.getValueAt(ligne, 1);
            prixInitial = (Integer) modeleProduits.getValueAt(ligne, 2);
            stockInitial = (Integer) modeleProduits.getValueAt(ligne, 3);
        }

        final JTextField champNom = new JTextField(nomInitial, 18);
        final JSpinner champPrix = new JSpinner(new SpinnerNumberModel(prixInitial, 1, 100_000_000, 1));
        final JSpinner champStock = new JSpinner(new SpinnerNumberModel(stockInitial, 0, 1_000_000, 1));
        ((JSpinner.DefaultEditor) champPrix.getEditor()).getTextField().setColumns(10);
        ((JSpinner.DefaultEditor) champStock.getEditor()).getTextField().setColumns(10);

        JPanel formulaire = new JPanel(new GridBagLayout());
        formulaire.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.anchor = GridBagConstraints.WEST;
        ajouterLigne(formulaire, c, 0, "Nom", champNom);
        ajouterLigne(formulaire, c, 1, "Prix", champPrix);
        ajouterLigne(formulaire, c, 2, edition ? "Nouveau stock" : "Stock initial", champStock);
        if (edition) {
            champNom.setEditable(false);
            champPrix.setEnabled(false);
            JLabel note = new JLabel("Seul le stock peut être modifié.");
            note.setForeground(GRIS);
            c.gridx = 0;
            c.gridy = 3;
            c.gridwidth = 2;
            c.insets = new Insets(8, 0, 0, 0);
            formulaire.add(note, c);
        }

        final Bouton ok = creerBoutonPrincipal(edition ? "Enregistrer" : "Ajouter", Pictogramme.VALIDER);
        final Bouton annuler = creerBoutonSecondaire("Annuler", null);
        final JDialog dialogue = creerDialogue(
                edition ? "Modifier le produit" : "Nouveau produit",
                edition ? nomInitial + "  (id " + idEdite + ")" : "Renseignez les informations du produit",
                edition ? Pictogramme.MODIFIER : Pictogramme.PLUS, formulaire, ok, annuler);

        ok.addActionListener(e -> {
            // valide la saisie en cours dans les champs numériques (sinon un nombre tapé
            // puis un clic direct sur le bouton gardait l'ancienne valeur)
            try {
                champPrix.commitEdit();
                champStock.commitEdit();
            } catch (java.text.ParseException ex) {
                erreur("Valeur numérique invalide.");
                return;
            }
            final String nom = champNom.getText().trim();
            final int prix = (Integer) champPrix.getValue();
            final int stock = (Integer) champStock.getValue();
            if (!edition) {
                if (nom.isEmpty()) {
                    erreur("Le nom du produit est obligatoire.");
                    champNom.requestFocusInWindow();
                    return;
                }
                if (nom.contains(";")) {
                    erreur("Le nom ne doit pas contenir de ';'.");
                    return;
                }
            }
            ok.setEnabled(false);
            annuler.setEnabled(false);
            executer(() -> {
                int id = edition ? idEdite : reseau.ajouter(nom, prix, stock);
                if (edition) {
                    reseau.modifierStock(idEdite, stock);
                }
                return new Object[] { id, reseau.lister() };
            }, resultat -> {
                @SuppressWarnings("unchecked")
                List<Produit> produits = (List<Produit>) resultat[1];
                idProduitChoisi = (Integer) resultat[0];
                remplirProduits(produits);
                dialogue.dispose();
                if (edition) {
                    succes("Stock du produit " + idEdite + " mis à " + FORMAT_NOMBRE.format(stock) + ".");
                } else {
                    succes("Produit \"" + nom + "\" ajouté (id " + resultat[0] + ").");
                }
            }, () -> {
                if (!connecte) {
                    dialogue.dispose();
                } else {
                    ok.setEnabled(true);
                    annuler.setEnabled(true);
                }
            });
        });

        afficherDialogue(dialogue, edition ? champStock : champNom);
    }

    private JDialog creerDialogue(String titre, String sousTitre, Pictogramme icone,
            JComponent formulaire, Bouton ok, Bouton annuler) {
        final JDialog d = new JDialog(this, titre, true);
        d.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        d.setLayout(new BorderLayout());
        d.getContentPane().setBackground(FOND);

        JPanel entete = new JPanel(new BorderLayout(12, 0));
        entete.setBackground(Theme.CARTE_HAUT);
        entete.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, BORDURE),
                BorderFactory.createEmptyBorder(14, 20, 14, 20)));
        JPanel textes = new JPanel(new GridLayout(2, 1, 0, 2));
        textes.setOpaque(false);
        JLabel t = new JLabel(titre);
        t.setFont(t.getFont().deriveFont(Font.BOLD, 17f));
        t.setForeground(BLEU_FONCE);
        JLabel st = new JLabel(sousTitre);
        st.setForeground(GRIS);
        textes.add(t);
        textes.add(st);
        entete.add(new JLabel(new Icone(icone, 28, BLEU)), BorderLayout.WEST);
        entete.add(textes, BorderLayout.CENTER);

        JPanel corps = new JPanel(new BorderLayout());
        corps.setBackground(FOND);
        corps.setBorder(BorderFactory.createEmptyBorder(16, 20, 8, 20));
        corps.add(formulaire, BorderLayout.CENTER);

        JPanel pied = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 10));
        pied.setBackground(FOND);
        pied.setBorder(BorderFactory.createEmptyBorder(0, 12, 6, 12));
        pied.add(annuler);
        pied.add(ok);

        d.add(entete, BorderLayout.NORTH);
        d.add(corps, BorderLayout.CENTER);
        d.add(pied, BorderLayout.SOUTH);
        d.getRootPane().setDefaultButton(ok);
        annuler.addActionListener(e -> d.dispose());
        d.getRootPane().registerKeyboardAction(e -> d.dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        d.setResizable(false);
        return d;
    }

    private void afficherDialogue(JDialog dialogue, Component focus) {
        dialogue.pack();
        dialogue.setMinimumSize(new Dimension(400, 0));
        dialogue.setLocationRelativeTo(this);
        if (focus != null) {
            SwingUtilities.invokeLater(focus::requestFocusInWindow);
        }
        dialogueOuvert = dialogue;
        dialogue.setVisible(true); // bloque jusqu'à la fermeture (fenêtre modale)
        dialogueOuvert = null;
    }

    private void ajouterLigne(JPanel carte, GridBagConstraints c, int ligne, String libelle, JComponent champ) {
        c.gridy = ligne;
        c.gridwidth = 1;
        c.gridx = 0;
        c.weightx = 0;
        c.fill = GridBagConstraints.NONE;
        c.insets = new Insets(6, 0, 6, 14);
        carte.add(new JLabel(libelle), c);
        c.gridx = 1;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(6, 0, 6, 0);
        carte.add(champ, c);
    }

    // =====================================================================
    // Mise en forme
    // =====================================================================

    /** Police plus moderne et plus lisible pour tous les composants Swing. */
    private static void appliquerPolice() {
        String famille = "Dialog";
        List<String> installees = Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
        for (String candidate : new String[] { "Segoe UI", "Inter", "Helvetica Neue", "SF Pro Text",
                "Ubuntu", "Cantarell", "Noto Sans", "DejaVu Sans" }) {
            if (installees.contains(candidate)) {
                famille = candidate;
                break;
            }
        }
        for (Object cle : java.util.Collections.list(UIManager.getDefaults().keys())) {
            Object valeur = UIManager.get(cle);
            if (valeur instanceof FontUIResource) {
                FontUIResource f = (FontUIResource) valeur;
                UIManager.put(cle, new FontUIResource(famille, f.getStyle(), Math.max(13, f.getSize())));
            }
        }
    }

    private void configurerTable(JTable table, TableRowSorter<DefaultTableModel> tri) {
        Theme.stylerTable(table);
        table.setFont(table.getFont().deriveFont(13.5f));
        table.setRowHeight(44);
        table.setShowVerticalLines(false);
        table.setGridColor(BORDURE);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setFillsViewportHeight(true);
        table.setRowSorter(tri);
        table.setSelectionBackground(new Color(0x3A2537));
        table.setSelectionForeground(Theme.TEXTE);
        table.setDefaultRenderer(Object.class, new RenduCellule());
        table.setDefaultRenderer(Integer.class, new RenduCellule());
        table.setDefaultRenderer(String.class, new RenduCellule());

        JTableHeader entete = table.getTableHeader();
        entete.setReorderingAllowed(false);
        entete.setPreferredSize(new Dimension(0, 42));   // style d'en-tête : Theme.stylerEntete
    }

    private void ajouterEcouteurRecherche(JTextField champ, Runnable filtrer) {
        champ.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                filtrer.run();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                filtrer.run();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                filtrer.run();
            }
        });
    }

    private static RowFilter<DefaultTableModel, Integer> texteFiltre(JTextField champ, int... colonnes) {
        String texte = champ.getText().trim();
        if (texte.isEmpty()) {
            return null;
        }
        return RowFilter.regexFilter("(?i)" + Pattern.quote(texte), colonnes);
    }

    private static DefaultTableModel creerModele(String[] colonnes, Class<?>[] types) {
        return new DefaultTableModel(colonnes, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int ligne, int colonne) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int colonne) {
                return types[colonne];
            }
        };
    }

    private static DecimalFormat creerFormat() {
        DecimalFormatSymbols symboles = new DecimalFormatSymbols();
        symboles.setGroupingSeparator(' ');
        return new DecimalFormat("#,##0", symboles);
    }

    /**
     * Alignement à droite des nombres, lignes alternées, stock faible en couleur.
     */
    private static class RenduCellule extends DefaultTableCellRenderer {
        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object valeur, boolean selectionne,
                boolean focus, int ligne, int colonne) {
            boolean nombre = valeur instanceof Integer;
            String colonneNom = table.getColumnName(colonne);
            boolean formate = nombre && colonneNom.matches("Prix|Stock|Quantité");
            Object affiche = formate ? FORMAT_NOMBRE.format(valeur) : valeur;
            super.getTableCellRendererComponent(table, affiche, selectionne, false, ligne, colonne);
            setHorizontalAlignment(nombre ? SwingConstants.RIGHT : SwingConstants.LEFT);
            setBorder(BorderFactory.createEmptyBorder(0, 18, 0, 18));
            setFont(table.getFont());
            if (!selectionne) {
                setBackground(ligne % 2 == 0 ? FOND : LIGNE_PAIRE);
                setForeground(colonne == 0 ? Theme.TEXTE_DOUX : Theme.TEXTE);
                if (nombre && "Stock".equals(colonneNom)) {
                    int stock = (Integer) valeur;
                    if (stock == 0) {
                        setForeground(ROUGE);
                        setFont(getFont().deriveFont(Font.BOLD));
                    } else if (stock <= SEUIL_STOCK_FAIBLE) {
                        setForeground(ORANGE);
                        setFont(getFont().deriveFont(Font.BOLD));
                    }
                }
            }
            return this;
        }
    }

    private static class RenduEntete extends DefaultTableCellRenderer {
        private static final long serialVersionUID = 1L;
        private final transient javax.swing.table.TableCellRenderer parDefaut;

        RenduEntete(javax.swing.table.TableCellRenderer parDefaut) {
            this.parDefaut = parDefaut;
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object valeur, boolean selectionne,
                boolean focus, int ligne, int colonne) {
            Component base = parDefaut.getTableCellRendererComponent(
                    table, valeur, selectionne, focus, ligne, colonne);
            if (base instanceof JLabel) {
                JLabel etiquette = (JLabel) base;
                etiquette.setOpaque(true);
                etiquette.setBackground(new Color(0xE6ECF4));
                etiquette.setForeground(BLEU_FONCE);
                etiquette.setFont(etiquette.getFont().deriveFont(Font.BOLD));
                etiquette.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, BORDURE),
                        BorderFactory.createEmptyBorder(0, 10, 0, 10)));
                Class<?> type = table.getColumnClass(colonne);
                etiquette.setHorizontalAlignment(
                        Integer.class.equals(type) ? SwingConstants.RIGHT : SwingConstants.LEFT);
            }
            return base;
        }
    }

    // ----- composants personnalisés -----

    /**
     * Bouton arrondi dessiné à la main : même rendu quel que soit le thème du
     * système.
     */
    private static class Bouton extends JButton {
        private static final long serialVersionUID = 1L;
        private static final Color FOND_DESACTIVE = Theme.SURFACE;
        boolean principal;   // pilule rose en dégradé
        boolean menu;        // ligne du menu latéral
        private boolean actif;

        void setActif(boolean a) {
            actif = a;
            setForeground(a ? Theme.TEXTE : Theme.TEXTE_DOUX);
            setFont(getFont().deriveFont(a ? Font.BOLD : Font.PLAIN));
            Icon i = getIcon();
            if (i instanceof Icone) {
                setIcon(new Icone(((Icone) i).type, 18, a ? Theme.ROSE : Theme.TEXTE_DOUX));
            }
            repaint();
        }

        private Color fond;
        private final Color survol;
        private final Color bordure;
        private final boolean transparent;

        Bouton(String texte, Color fond, Color survol, Color texteCouleur, Color bordure) {
            super(texte);
            this.fond = fond;
            this.transparent = fond == null;
            this.survol = survol;
            this.bordure = bordure;
            setForeground(texteCouleur);
            setFocusPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setIconTextGap(8);
            setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        void setIcone(Pictogramme type, Color couleur) {
            if (type == null) {
                return; // bouton sans icône
            }
            setIcon(new Icone(type, 18, couleur));
            setDisabledIcon(new Icone(type, 18, Theme.TEXTE_PALE));
        }

        void setFond(Color nouveau) {
            this.fond = nouveau;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Theme.lisse(g);
            int w = getWidth();
            int h = getHeight();
            boolean survole = isEnabled() && (getModel().isRollover() || getModel().isPressed());
            float rayon = menu ? 14 : h;   // pilule, ou coins doux pour le menu
            RoundRectangle2D forme = new RoundRectangle2D.Float(0.5f, 0.5f, w - 1.5f, h - 1.5f, rayon, rayon);
            if (menu) {
                if (actif) {
                    g2.setPaint(new java.awt.GradientPaint(0, 0, Theme.MAUVE_CLAIR, w, 0, Theme.MAUVE));
                    g2.fill(forme);
                    g2.setColor(Theme.alpha(Theme.ROSE, 70));
                    g2.draw(forme);
                } else if (survole) {
                    g2.setColor(Theme.SURFACE);
                    g2.fill(forme);
                }
            } else if (principal && isEnabled()) {
                g2.setPaint(new java.awt.GradientPaint(0, 0, survole ? Theme.ROSE : Theme.ROSE_FONCE, w, h,
                        survole ? new Color(0xF6C9E2) : Theme.ROSE));
                g2.fill(forme);
            } else {
                Color c;
                if (!isEnabled()) {
                    c = fond == null ? null : FOND_DESACTIVE;
                } else if (survole) {
                    c = transparent ? (fond != null ? fond : survol) : survol;
                } else {
                    c = fond;
                }
                if (c != null) {
                    g2.setColor(c);
                    g2.fill(forme);
                }
                if (bordure != null) {
                    g2.setColor(bordure);
                    g2.draw(forme);
                }
            }
            g2.dispose();
            super.paintComponent(g);   // texte désactivé : couleur Button.disabledText du thème
        }
    }

    /** Champ texte qui affiche un texte d'aide grisé tant qu'il est vide. */
    private static class ChampIndice extends JTextField {
        private static final long serialVersionUID = 1L;
        private final String indice;

        ChampIndice(String indice, int colonnes) {
            super(colonnes);
            this.indice = indice;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (getText().isEmpty()) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                        RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setColor(Theme.TEXTE_PALE);
                g2.setFont(getFont());
                java.awt.FontMetrics fm = g2.getFontMetrics();
                g2.drawString(indice, getInsets().left, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
                g2.dispose();
            }
        }
    }

    private enum Pictogramme {
        ACCUEIL, PRODUITS, COMMANDES, RECHERCHE, ACTUALISER, PLUS, MODIFIER,
        DECONNEXION, CONNEXION, VALIDER, CROIX, SIGNAL
    }

    /** Icônes dessinées en code (aucun fichier image nécessaire). */
    private static class Icone implements Icon {
        final Pictogramme type;
        private final int taille;
        private final Color couleur;

        Icone(Pictogramme type, int taille, Color couleur) {
            this.type = type;
            this.taille = taille;
            this.couleur = couleur;
        }

        @Override
        public int getIconWidth() {
            return taille;
        }

        @Override
        public int getIconHeight() {
            return taille;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g2.translate(x, y);
            double echelle = taille / 24.0;
            g2.scale(echelle, echelle);
            g2.setColor(couleur);
            g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            switch (type) {
                case ACCUEIL:
                    g2.draw(chemin(3, 11, 12, 3, 21, 11));
                    g2.draw(chemin(5, 10, 5, 20, 19, 20, 19, 10));
                    g2.draw(chemin(10, 20, 10, 14, 14, 14, 14, 20));
                    break;
                case PRODUITS:
                    g2.draw(fermer(chemin(12, 2.5, 20.5, 7, 20.5, 17, 12, 21.5, 3.5, 17, 3.5, 7)));
                    g2.draw(chemin(3.5, 7, 12, 12, 20.5, 7));
                    g2.draw(new Line2D.Double(12, 12, 12, 21.5));
                    break;
                case COMMANDES:
                    g2.draw(new RoundRectangle2D.Double(5, 3, 14, 18, 4, 4));
                    g2.draw(new Line2D.Double(9, 9, 15, 9));
                    g2.draw(new Line2D.Double(9, 13, 15, 13));
                    g2.draw(new Line2D.Double(9, 17, 12, 17));
                    break;
                case RECHERCHE:
                    g2.draw(new Ellipse2D.Double(3.5, 3.5, 13, 13));
                    g2.draw(new Line2D.Double(14.5, 14.5, 20.5, 20.5));
                    break;
                case ACTUALISER:
                    g2.draw(new Arc2D.Double(4, 4, 16, 16, 40, 280, Arc2D.OPEN));
                    double ang = Math.toRadians(320);
                    double bx = 12 + 8 * Math.cos(ang);
                    double by = 12 - 8 * Math.sin(ang);
                    g2.draw(chemin(bx + 4.5, by - 4.5, bx, by, bx + 5, by + 1.5));
                    break;
                case PLUS:
                    g2.draw(new Line2D.Double(12, 5, 12, 19));
                    g2.draw(new Line2D.Double(5, 12, 19, 12));
                    break;
                case MODIFIER:
                    g2.draw(fermer(chemin(4, 20, 5, 15, 16, 4, 20, 8, 9, 19)));
                    g2.draw(new Line2D.Double(14, 6, 18, 10));
                    break;
                case DECONNEXION:
                    g2.draw(chemin(10, 4, 5, 4, 5, 20, 10, 20));
                    g2.draw(new Line2D.Double(9, 12, 20, 12));
                    g2.draw(chemin(16, 8, 20, 12, 16, 16));
                    break;
                case CONNEXION:
                    g2.draw(chemin(14, 4, 19, 4, 19, 20, 14, 20));
                    g2.draw(new Line2D.Double(4, 12, 15, 12));
                    g2.draw(chemin(11, 8, 15, 12, 11, 16));
                    break;
                case CROIX:
                    g2.draw(new Line2D.Double(6, 6, 18, 18));
                    g2.draw(new Line2D.Double(18, 6, 6, 18));
                    break;
                case SIGNAL:
                    g2.fill(new Ellipse2D.Double(9.8, 9.8, 4.4, 4.4));
                    g2.draw(new Arc2D.Double(6.5, 6.5, 11, 11, -45, 90, Arc2D.OPEN));
                    g2.draw(new Arc2D.Double(6.5, 6.5, 11, 11, 135, 90, Arc2D.OPEN));
                    g2.draw(new Arc2D.Double(2.5, 2.5, 19, 19, -45, 90, Arc2D.OPEN));
                    g2.draw(new Arc2D.Double(2.5, 2.5, 19, 19, 135, 90, Arc2D.OPEN));
                    break;
                case VALIDER:
                default:
                    g2.draw(chemin(5, 12.5, 10, 17.5, 19, 7));
                    break;
            }
            g2.dispose();
        }

        private static Path2D.Double chemin(double... p) {
            Path2D.Double chemin = new Path2D.Double();
            chemin.moveTo(p[0], p[1]);
            for (int i = 2; i + 1 < p.length; i += 2) {
                chemin.lineTo(p[i], p[i + 1]);
            }
            return chemin;
        }

        private static Path2D.Double fermer(Path2D.Double chemin) {
            chemin.closePath();
            return chemin;
        }
    }

    // =====================================================================
    // Actions
    // =====================================================================

    /**
     * Connexion au serveur ; chaque clic affiche une petite fenêtre flottante en
     * bas avec le résultat.
     */
    private void connecter() {
        if (connecte) {
            succes("Déjà connecté en tant que " + NOM_ADMIN + " à " + hoteServeur + ":" + portServeur + ".");
            return;
        }
        final String hote = hoteServeur;
        final int port = portServeur;
        boutonConnexion.setEnabled(false);
        info("Connexion à " + hote + ":" + port + "...");
        executer(() -> {
            reseau.connecter(hote, port, NOM_ADMIN);
            return new Object[] { reseau.lister(), reseau.toutesCommandes() };
        }, resultat -> {
            @SuppressWarnings("unchecked")
            List<Produit> produits = (List<Produit>) resultat[0];
            @SuppressWarnings("unchecked")
            List<Commande> commandes = (List<Commande>) resultat[1];
            remplirProduits(produits);
            remplirCommandes(commandes);
            definirConnexion(true);
            remplirCommandes(commandes);
            succes("Connecté en tant que " + NOM_ADMIN + " à " + hote + ":" + port + ".");
            ecouteur.demarrer(hote, port, NOM_ADMIN, this::surEvenement, actif -> {
                enDirect = actif && connecte;
                mettreAJourSignal();
            });
        }, () -> {
            definirConnexion(false);
            erreur("Non connecté : impossible de joindre le serveur " + hote + ":" + port + ".");
        });
    }

    private void actionDeconnexion() {
        if (!connecte) {
            return;
        }
        int choix = JOptionPane.showConfirmDialog(this, "Voulez-vous vraiment vous déconnecter du serveur ?",
                "Déconnexion", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (choix != JOptionPane.YES_OPTION) {
            return;
        }
        reseau.fermer();
        modeleProduits.setRowCount(0);
        modeleCommandes.setRowCount(0);
        nomsProduits.clear();
        idProduitChoisi = -1;
        rechercheProduit.setText("");
        rechercheCommande.setText("");
        remplirProduits(new ArrayList<>());
        remplirCommandes(new ArrayList<>());
        definirConnexion(false);
        afficherPage("accueil");
        info("Déconnecté du serveur.");
    }

    private void actualiserProduits() {
        activerActions(false);
        executer(reseau::lister, produits -> {
            remplirProduits(produits);
            activerActions(connecte);
            succes("Liste des produits actualisée.");
        }, () -> activerActions(connecte));
    }

    private void actualiserCommandes() {
        activerActions(false);
        executer(() -> new Object[] { reseau.lister(), reseau.toutesCommandes() }, resultat -> {
            @SuppressWarnings("unchecked")
            List<Produit> produits = (List<Produit>) resultat[0];
            @SuppressWarnings("unchecked")
            List<Commande> commandes = (List<Commande>) resultat[1];
            remplirProduits(produits);
            remplirCommandes(commandes);
            activerActions(connecte);
            succes("Liste des commandes actualisée.");
        }, () -> activerActions(connecte));
    }

    // =====================================================================
    // Mises à jour en direct (Membre 6)
    // =====================================================================

    /** Appelé dans le thread Swing pour chaque annonce EVT;... du serveur. */
    private void surEvenement(String ligne) {
        String[] c = ligne.split(";", -1);
        if (c.length >= 4 && c[1].equals("AJOUT")) {
            try {   // EVT;AJOUT;idProduit;nom;prix;stock : nom connu tout de suite
                nomsProduits.put(Integer.parseInt(c[2]), c[3]);
            } catch (NumberFormatException e) {
                return;
            }
        }
        if (c.length >= 7 && c[1].equals("COMMANDE")) {
            // EVT;COMMANDE;idCommande;client;idProduit;quantite;stockRestant
            try {
                String nom = nomsProduits.getOrDefault(Integer.parseInt(c[4]), "produit " + c[4]);
                direct("Nouvelle commande n°" + c[2] + " : " + c[3] + ", " + c[5] + " × " + nom
                        + " (stock restant : " + c[6] + ")");
            } catch (NumberFormatException e) {
                return;
            }
        }
        // AJOUT et STOCK : les listes se mettent simplement à jour
        if (rafraichissementDirect == null) {
            // une rafale d'annonces (ex. 20 achats simultanés) ne déclenche qu'un rechargement
            rafraichissementDirect = new Timer(300, e -> rechargerEnSilence());
            rafraichissementDirect.setRepeats(false);
        }
        rafraichissementDirect.restart();
    }

    private void rechargerEnSilence() {
        if (!connecte) {
            return;
        }
        executer(() -> new Object[] { reseau.lister(), reseau.toutesCommandes() }, resultat -> {
            @SuppressWarnings("unchecked")
            List<Produit> produits = (List<Produit>) resultat[0];
            @SuppressWarnings("unchecked")
            List<Commande> commandes = (List<Commande>) resultat[1];
            remplirProduits(produits);
            remplirCommandes(commandes);
        }, () -> { });
    }

    private void direct(String message) {
        etat.setForeground(Theme.ROSE);
        etat.setIcon(new Icone(Pictogramme.SIGNAL, 14, Theme.ROSE));
        etat.setText(" " + message);
    }

    // =====================================================================
    // Réseau
    // =====================================================================

    /**
     * Exécute un appel réseau dans un SwingWorker.
     * succes est appelé dans le thread Swing avec le résultat ; echec après
     * affichage de l'erreur.
     */
    private <T> void executer(Callable<T> appel, Consumer<T> succes, Runnable echec) {
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return appel.call();
            }

            @Override
            protected void done() {
                try {
                    succes.accept(get());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    Throwable cause = e.getCause();
                    if (cause instanceof ErreurServeurException) {
                        erreur(cause.getMessage());
                    } else if (cause instanceof IOException) {
                        reseau.fermer();
                        definirConnexion(false);
                        erreur("Problème de connexion : " + cause.getMessage());
                    } else {
                        erreur("Erreur inattendue : " + cause);
                    }
                    echec.run();
                }
            }
        }.execute();
    }

    // =====================================================================
    // Affichage des données
    // =====================================================================

    private void remplirProduits(List<Produit> produits) {
        int idAConserver = idProduitChoisi;
        nomsProduits.clear();
        modeleProduits.setRowCount(0);
        int stockTotal = 0;
        int enAlerte = 0;
        for (Produit p : produits) {
            int stock = p.getStock();
            nomsProduits.put(p.getId(), p.getNom());
            modeleProduits.addRow(new Object[] { p.getId(), p.getNom(), p.getPrix(), stock });
            stockTotal += stock;
            if (stock <= SEUIL_STOCK_FAIBLE) {
                enAlerte++;
            }
        }
        resumeProduits.setText(produits.size() + " produit(s)  |  stock total : "
                + FORMAT_NOMBRE.format(stockTotal) + "  |  stock faible : " + enAlerte);
        valeurProduits.setText(String.valueOf(produits.size()));
        valeurStock.setText(FORMAT_NOMBRE.format(stockTotal));
        valeurFaible.setText(String.valueOf(enAlerte));
        List<String> noms = new ArrayList<>();
        List<Integer> stocks = new ArrayList<>();
        for (Produit p : produits) {
            noms.add(p.getNom());
            stocks.add(p.getStock());
        }
        graphiqueStock.setDonnees(noms, stocks, SEUIL_STOCK_FAIBLE, "seuil stock faible (" + SEUIL_STOCK_FAIBLE + ")");
        selectionnerProduit(idAConserver);
    }

    /** Numéro de la commande sélectionnée, ou -1. */
    private int idCommandeChoisie() {
        int vue = tableCommandes.getSelectedRow();
        if (vue < 0) {
            return -1;
        }
        return (Integer) modeleCommandes.getValueAt(tableCommandes.convertRowIndexToModel(vue), 0);
    }

    /** Seuls les changements permis par l'état actuel sont cliquables. */
    private void mettreAJourBoutonsStatut() {
        Commande.Statut statut = connecte ? statutsCommandes.get(idCommandeChoisie()) : null;
        boutonConfirmer.setEnabled(statut != null && statut.peutDevenir(Commande.Statut.CONFIRMEE));
        boutonLivrer.setEnabled(statut != null && statut.peutDevenir(Commande.Statut.LIVREE));
        boutonAnnuler.setEnabled(statut != null && statut.peutDevenir(Commande.Statut.ANNULEE));
    }

    private void changerStatut(Commande.Statut statut) {
        int id = idCommandeChoisie();
        if (id < 0) {
            return;
        }
        if (statut == Commande.Statut.ANNULEE && JOptionPane.showConfirmDialog(this,
                "Annuler la commande n°" + id + " ? La quantité sera remise en stock.",
                "Annulation", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE) != JOptionPane.YES_OPTION) {
            return;
        }
        executer(() -> {
            reseau.changerStatut(id, statut);
            return id;
        }, resultat -> {
            succes("Commande n°" + id + " : " + statut.getLibelle().toLowerCase() + ".");
            rechargerEnSilence();
        }, this::rechargerEnSilence);
    }

    private void remplirCommandes(List<Commande> commandes) {
        int idAConserver = idCommandeChoisie();
        statutsCommandes.clear();
        modeleCommandes.setRowCount(0);
        int unites = 0;
        for (Commande c : commandes) {
            String nom = nomsProduits.get(c.getIdProduit());
            String produit = nom == null ? "Produit " + c.getIdProduit()
                    : c.getIdProduit() + " - " + nom;
            statutsCommandes.put(c.getId(), c.getStatut());
            modeleCommandes.addRow(new Object[] { c.getId(), c.getClient(), produit, c.getQuantite(),
                    c.getStatut().getLibelle() });
            if (c.getStatut() != Commande.Statut.ANNULEE) {
                unites += c.getQuantite();
            }
        }
        valeurCommandes.setText(String.valueOf(commandes.size()));
        remplirDernieres(commandes);
        resumeCommandes.setText(commandes.size() + " commande(s)  |  " + FORMAT_NOMBRE.format(unites)
                + " unité(s) commandée(s)");
        for (int i = 0; i < modeleCommandes.getRowCount(); i++) {
            if ((Integer) modeleCommandes.getValueAt(i, 0) == idAConserver) {
                int vue = tableCommandes.convertRowIndexToView(i);
                if (vue >= 0) {
                    tableCommandes.setRowSelectionInterval(vue, vue);
                }
            }
        }
        mettreAJourBoutonsStatut();
    }

    /** Carte « Dernières commandes » de l'accueil : les 3 plus récentes. */
    private void remplirDernieres(List<Commande> commandes) {
        listeDernieres.removeAll();
        if (commandes.isEmpty()) {
            JLabel vide = Theme.texte(connecte ? "Aucune commande pour l'instant."
                    : "Connectez-vous pour voir les commandes.", 13f, false, Theme.TEXTE_PALE);
            vide.setBorder(BorderFactory.createEmptyBorder(24, 0, 0, 0));
            listeDernieres.add(vide);
        }
        int debut = Math.max(0, commandes.size() - 3);
        for (int i = commandes.size() - 1; i >= debut; i--) {
            Commande c = commandes.get(i);
            JPanel ligne = new JPanel(new BorderLayout(12, 0));
            ligne.setOpaque(false);
            ligne.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(i == commandes.size() - 1 ? 0 : 1, 0, 0, 0, Theme.BORDURE),
                    BorderFactory.createEmptyBorder(7, 0, 7, 0)));
            ligne.add(new Theme.Avatar(c.getClient(), 30), BorderLayout.WEST);
            JPanel textes = new JPanel(new GridLayout(2, 1));
            textes.setOpaque(false);
            textes.add(Theme.texte(c.getClient(), 13f, true, Theme.TEXTE));
            textes.add(Theme.texte("Commande n°" + c.getId(), 11.5f, false, Theme.TEXTE_PALE));
            ligne.add(textes, BorderLayout.CENTER);
            String nom = nomsProduits.getOrDefault(c.getIdProduit(), "Produit " + c.getIdProduit());
            JPanel droite = new JPanel(new GridLayout(2, 1));
            droite.setOpaque(false);
            JLabel qte = Theme.texte(c.getQuantite() + " ×", 13f, true, Theme.ROSE);
            qte.setHorizontalAlignment(SwingConstants.RIGHT);
            JLabel produit = Theme.texte(nom, 11.5f, false, Theme.TEXTE_DOUX);
            produit.setHorizontalAlignment(SwingConstants.RIGHT);
            droite.add(qte);
            droite.add(produit);
            ligne.add(droite, BorderLayout.EAST);
            ligne.setAlignmentX(Component.LEFT_ALIGNMENT);
            ligne.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
            listeDernieres.add(ligne);
        }
        listeDernieres.revalidate();
        listeDernieres.repaint();
    }

    private int indexModeleProduit(int id) {
        for (int i = 0; i < modeleProduits.getRowCount(); i++) {
            if ((Integer) modeleProduits.getValueAt(i, 0) == id) {
                return i;
            }
        }
        return -1;
    }

    private void selectionnerProduit(int id) {
        int ligne = id >= 0 ? indexModeleProduit(id) : -1;
        if (ligne >= 0) {
            int vue = tableProduits.convertRowIndexToView(ligne);
            if (vue >= 0) {
                tableProduits.setRowSelectionInterval(vue, vue);
                mettreAJourSelection();
                return;
            }
        }
        tableProduits.clearSelection();
        mettreAJourSelection();
    }

    private void mettreAJourSelection() {
        int vue = tableProduits.getSelectedRow();
        if (vue < 0) {
            idProduitChoisi = -1;
        } else {
            int ligne = tableProduits.convertRowIndexToModel(vue);
            idProduitChoisi = (Integer) modeleProduits.getValueAt(ligne, 0);
        }
        boutonModifier.setEnabled(connecte && idProduitChoisi >= 0);
    }

    // =====================================================================
    // État de l'interface
    // =====================================================================

    private void mettreAJourSignal() {
        Color c = connecte ? VERT : ROUGE;
        signal.setIcon(new Icone(Pictogramme.SIGNAL, 20, c));
        signal.setToolTipText(!connecte
                ? "Non connecté au serveur (cliquer pour vérifier)"
                : enDirect ? "Connecté, mises à jour en direct (cliquer pour vérifier)"
                        : "Connecté, sans mises à jour en direct (cliquer pour vérifier)");
        piluleDirect.setText(!connecte ? "Hors ligne" : enDirect ? "● En direct" : "Connecté");
        piluleDirect.setCouleur(!connecte ? Theme.TEXTE_PALE : enDirect ? Theme.VERT : Theme.ORANGE);
    }

    /**
     * Teste que le serveur répond encore ; manuel = clic sur l'icône (le résultat
     * est écrit dans la barre d'état).
     */
    private void verifierConnexion(boolean manuel) {
        if (verificationEnCours) {
            return;
        }
        if (!connecte) {
            if (manuel) {
                info("Non connecté au serveur.");
            }
            return;
        }
        verificationEnCours = true;
        signal.setIcon(new Icone(Pictogramme.SIGNAL, 20, ORANGE));
        executer(() -> reseau.lister(), liste -> {
            verificationEnCours = false;
            mettreAJourSignal();
            if (manuel) {
                succes("Le serveur répond : toujours connecté.");
            }
        }, () -> {
            verificationEnCours = false;
            mettreAJourSignal();
        });
    }

    private void definirConnexion(boolean actif) {
        connecte = actif;
        if (!actif) {
            ecouteur.arreter();
            enDirect = false;
        }
        mettreAJourSignal();
        puce.setForeground(actif ? new Color(0x4CD08A) : new Color(0xE57373));
        texteConnexion.setText(actif ? "Connecté" : "Hors ligne");
        boutonConnexion.setEnabled(true);
        boutonConnexion.setVisible(!actif); // le bouton disparaît tant qu'on est connecté
        boutonDeconnexion.setEnabled(actif);
        activerActions(actif);
        mettreAJourSelection();
        mettreAJourBoutonsStatut();
    }

    private void activerActions(boolean actif) {
        actionNouveau.setEnabled(actif);
        boutonNouveau.setEnabled(actif);
        boutonActualiserProduits.setEnabled(actif);
        boutonActualiserCommandes.setEnabled(actif);
        boutonModifier.setEnabled(actif && idProduitChoisi >= 0);
    }

    private void info(String message) {
        etat.setForeground(GRIS);
        etat.setIcon(null);
        etat.setText(message);
    }

    private void succes(String message) {
        etat.setForeground(VERT);
        etat.setIcon(new Icone(Pictogramme.VALIDER, 14, VERT));
        etat.setText(" " + message);
    }

    /**
     * Une fenêtre d'erreur n'apparaît que si
     * une fenêtre flottante est ouverte (formulaire à corriger), pas pour la
     * connexion.
     */
    private void erreur(String message) {
        etat.setForeground(ROUGE);
        etat.setIcon(new Icone(Pictogramme.CROIX, 14, ROUGE));
        etat.setText(" " + message);
        if (dialogueOuvert != null) {
            JOptionPane.showMessageDialog(dialogueOuvert, message, "Erreur", JOptionPane.ERROR_MESSAGE);
        }
    }

    public static void main(String[] args) {
        // usage facultatif : java boutique.client.FenetreAdmin [hote] [port]
        final String hote = args.length > 0 ? args[0] : HOTE_DEFAUT;
        int portLu = PORT_DEFAUT;
        if (args.length > 1) {
            try {
                portLu = Integer.parseInt(args[1]);
            } catch (NumberFormatException e) {
                // port invalide : on garde la valeur par défaut
            }
        }
        final int port = portLu;
        SwingUtilities.invokeLater(() -> new FenetreAdmin(hote, port).setVisible(true));
    }
}
