package com.petitemaison.catalogue.image;

import com.drew.imaging.ImageMetadataReader;
import com.drew.metadata.Metadata;
import com.drew.metadata.exif.ExifIFD0Directory;
import org.springframework.stereotype.Component;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Iterator;

/**
 * Traitement de toute image envoyée (ADR 003). Le fichier reçu n'est jamais stocké tel quel :
 *
 * <ol>
 *   <li>le vrai type est reconnu par les premiers octets (JPEG, PNG, WebP), jamais par l'extension ;</li>
 *   <li>les dimensions sont lues dans l'en-tête AVANT de décoder : une « bombe de décompression »
 *       (quelques Ko qui annoncent des milliards de pixels) est refusée sans saturer la mémoire ;</li>
 *   <li>l'orientation EXIF est appliquée, puis l'image est redimensionnée et réencodée en JPEG :
 *       un fichier piégé est neutralisé, et toutes les métadonnées disparaissent (GPS compris).</li>
 * </ol>
 */
@Component
public class TraitementImage {

    public static final long TAILLE_MAX_OCTETS = 5L * 1024 * 1024;
    public static final int COTE_MAX_SORTIE = 1200;
    /** Au-delà, refus avant décodage : 40 mégapixels décodés pèsent déjà 160 Mo en mémoire. */
    static final long PIXELS_MAX = 40_000_000L;
    static final int COTE_MAX_ENTREE = 10_000;
    private static final float QUALITE_JPEG = 0.85f;

    static {
        // Pas de fichier temporaire sur le disque : le conteneur a un système de fichiers en lecture seule
        ImageIO.setUseCache(false);
        // Dans le jar exécutable de Spring Boot, ImageIO ne découvre pas seul les lecteurs ajoutés
        // par TwelveMonkeys (dont le WebP) : on relance la recherche avec le bon chargeur de classes
        ImageIO.scanForPlugins();
    }

    /** Arrêt au démarrage si un format accepté n'a pas de lecteur : mieux qu'un refus à l'usage. */
    public TraitementImage() {
        for (FormatImage format : FormatImage.values()) {
            if (!ImageIO.getImageReadersByFormatName(format.nomImageIO()).hasNext()) {
                throw new IllegalStateException("Aucun lecteur d'image disponible pour " + format);
            }
        }
    }

    public ImageTraitee traiter(byte[] fichier) {
        if (fichier == null || fichier.length == 0) {
            throw new ImageInvalideException("Le fichier est vide");
        }
        if (fichier.length > TAILLE_MAX_OCTETS) {
            throw new ImageTropLourdeException(TAILLE_MAX_OCTETS);
        }
        FormatImage format = FormatImage.reconnaitre(fichier)
                .orElseThrow(() -> new ImageInvalideException("Seules les images JPEG, PNG et WebP sont acceptées"));

        BufferedImage image = lire(fichier, format);
        BufferedImage redressee = redresser(image, orientation(fichier));
        return new ImageTraitee("image/jpeg", encoderJpeg(reduire(redressee)));
    }

    /** Décodage sous contrôle : lecteur du format reconnu uniquement, dimensions vérifiées d'abord. */
    private static BufferedImage lire(byte[] fichier, FormatImage format) {
        try (ImageInputStream entree = ImageIO.createImageInputStream(new ByteArrayInputStream(fichier))) {
            Iterator<ImageReader> lecteurs = ImageIO.getImageReadersByFormatName(format.nomImageIO());
            if (!lecteurs.hasNext()) {
                throw new IllegalStateException("Aucun lecteur ImageIO pour " + format);
            }
            ImageReader lecteur = lecteurs.next();
            try {
                lecteur.setInput(entree, true, true);
                int largeur = lecteur.getWidth(0);
                int hauteur = lecteur.getHeight(0);
                if (largeur > COTE_MAX_ENTREE || hauteur > COTE_MAX_ENTREE
                        || (long) largeur * hauteur > PIXELS_MAX) {
                    throw new ImageInvalideException("Image trop grande : %d x %d pixels".formatted(largeur, hauteur));
                }
                return lecteur.read(0);
            } finally {
                lecteur.dispose();
            }
        } catch (IOException | RuntimeException e) {
            if (e instanceof ImageInvalideException invalide) {
                throw invalide;
            }
            throw new ImageInvalideException("Image illisible ou corrompue");
        }
    }

    /** Orientation EXIF (1 à 8) ; 1 (aucune rotation) si absente ou illisible. */
    private static int orientation(byte[] fichier) {
        try {
            Metadata metadonnees = ImageMetadataReader.readMetadata(new ByteArrayInputStream(fichier));
            ExifIFD0Directory exif = metadonnees.getFirstDirectoryOfType(ExifIFD0Directory.class);
            if (exif != null && exif.containsTag(ExifIFD0Directory.TAG_ORIENTATION)) {
                return exif.getInt(ExifIFD0Directory.TAG_ORIENTATION);
            }
        } catch (Exception e) {
            // Métadonnées absentes ou illisibles : l'image est gardée telle quelle
        }
        return 1;
    }

    /** Applique l'orientation EXIF : sans cela, une photo prise au téléphone apparaîtrait couchée. */
    static BufferedImage redresser(BufferedImage image, int orientation) {
        int l = image.getWidth();
        int h = image.getHeight();
        AffineTransform t = new AffineTransform();
        boolean pivotee = orientation >= 5 && orientation <= 8;
        switch (orientation) {
            case 2 -> { t.translate(l, 0); t.scale(-1, 1); }
            case 3 -> { t.translate(l, h); t.rotate(Math.PI); }
            case 4 -> { t.translate(0, h); t.scale(1, -1); }
            case 5 -> { t.rotate(-Math.PI / 2); t.scale(-1, 1); }
            case 6 -> { t.translate(h, 0); t.rotate(Math.PI / 2); }
            case 7 -> { t.scale(-1, 1); t.translate(-h, 0); t.translate(0, l); t.rotate(3 * Math.PI / 2); }
            case 8 -> { t.translate(0, l); t.rotate(3 * Math.PI / 2); }
            default -> { return image; }
        }
        BufferedImage resultat = new BufferedImage(pivotee ? h : l, pivotee ? l : h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = resultat.createGraphics();
        try {
            g.drawImage(image, t, null);
        } finally {
            g.dispose();
        }
        return resultat;
    }

    /**
     * Réduit au plus COTE_MAX_SORTIE pixels sur le plus grand côté (jamais d'agrandissement),
     * sur fond blanc : le JPEG n'a pas de transparence.
     */
    static BufferedImage reduire(BufferedImage image) {
        double echelle = Math.min(1.0, (double) COTE_MAX_SORTIE / Math.max(image.getWidth(), image.getHeight()));
        int largeur = Math.max(1, (int) Math.round(image.getWidth() * echelle));
        int hauteur = Math.max(1, (int) Math.round(image.getHeight() * echelle));
        BufferedImage resultat = new BufferedImage(largeur, hauteur, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = resultat.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, largeur, hauteur);
            g.drawImage(image, 0, 0, largeur, hauteur, null);
        } finally {
            g.dispose();
        }
        return resultat;
    }

    /** Réencodage JPEG sans aucune métadonnée reprise de l'original. */
    private static byte[] encoderJpeg(BufferedImage image) {
        ImageWriter redacteur = ImageIO.getImageWritersByFormatName("jpeg").next();
        ByteArrayOutputStream octets = new ByteArrayOutputStream();
        try (ImageOutputStream sortie = ImageIO.createImageOutputStream(octets)) {
            redacteur.setOutput(sortie);
            ImageWriteParam parametres = redacteur.getDefaultWriteParam();
            parametres.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            parametres.setCompressionQuality(QUALITE_JPEG);
            redacteur.write(null, new IIOImage(image, null, null), parametres);
        } catch (IOException e) {
            throw new IllegalStateException("Réencodage JPEG impossible", e);
        } finally {
            redacteur.dispose();
        }
        return octets.toByteArray();
    }

    /** Formats acceptés, reconnus par leur signature (« nombres magiques »). */
    enum FormatImage {
        JPEG("jpeg"),
        PNG("png"),
        WEBP("webp");

        private static final byte[] SIGNATURE_PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

        private final String nomImageIO;

        FormatImage(String nomImageIO) {
            this.nomImageIO = nomImageIO;
        }

        String nomImageIO() {
            return nomImageIO;
        }

        static java.util.Optional<FormatImage> reconnaitre(byte[] o) {
            if (o.length >= 3 && (o[0] & 0xFF) == 0xFF && (o[1] & 0xFF) == 0xD8 && (o[2] & 0xFF) == 0xFF) {
                return java.util.Optional.of(JPEG);
            }
            if (o.length >= 8 && Arrays.equals(Arrays.copyOf(o, 8), SIGNATURE_PNG)) {
                return java.util.Optional.of(PNG);
            }
            if (o.length >= 12 && o[0] == 'R' && o[1] == 'I' && o[2] == 'F' && o[3] == 'F'
                    && o[8] == 'W' && o[9] == 'E' && o[10] == 'B' && o[11] == 'P') {
                return java.util.Optional.of(WEBP);
            }
            return java.util.Optional.empty();
        }
    }
}
