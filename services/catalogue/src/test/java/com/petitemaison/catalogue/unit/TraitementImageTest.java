package com.petitemaison.catalogue.unit;

import com.drew.imaging.ImageMetadataReader;
import com.drew.metadata.Metadata;
import com.drew.metadata.exif.ExifIFD0Directory;
import com.drew.metadata.exif.GpsDirectory;
import com.petitemaison.catalogue.image.ImageInvalideException;
import com.petitemaison.catalogue.image.ImageTraitee;
import com.petitemaison.catalogue.image.ImageTropLourdeException;
import com.petitemaison.catalogue.image.TraitementImage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Traitement des images envoyées (ADR 003), sans Spring. */
class TraitementImageTest {

    private final TraitementImage traitement = new TraitementImage();

    @ParameterizedTest
    @ValueSource(strings = {"produit.webp", "transparent.png", "photo-gps-orientation.jpg"})
    void lesTroisFormatsAcceptesSontReencodesEnJpeg(String fichier) throws IOException {
        ImageTraitee image = traitement.traiter(ressource(fichier));

        assertThat(image.typeContenu()).isEqualTo("image/jpeg");
        assertThat(lire(image)).isNotNull();
        assertThat(image.contenu()).startsWith((byte) 0xFF, (byte) 0xD8, (byte) 0xFF);
    }

    @Test
    void lesMetadonneesDontLeGpsSontSupprimees() throws Exception {
        // La photo d'origine contient des coordonnées GPS et la marque du téléphone
        assertThat(metadonnees(ressource("photo-gps-orientation.jpg")).getFirstDirectoryOfType(GpsDirectory.class))
                .isNotNull();

        Metadata apres = metadonnees(traitement.traiter(ressource("photo-gps-orientation.jpg")).contenu());

        assertThat(apres.getFirstDirectoryOfType(GpsDirectory.class)).isNull();
        assertThat(apres.getFirstDirectoryOfType(ExifIFD0Directory.class)).isNull();
    }

    @Test
    void laPhotoEstRedresseeSelonSonOrientationExif() throws IOException {
        // Stockée en 80 x 40 avec une bande bleue à gauche, orientation 6 (pivoter de 90° à droite)
        BufferedImage image = lire(traitement.traiter(ressource("photo-gps-orientation.jpg")));

        // Affichée debout : 40 x 80, et la bande bleue de gauche se retrouve en haut
        assertThat(image.getWidth()).isEqualTo(40);
        assertThat(image.getHeight()).isEqualTo(80);
        assertThat(estBleu(image.getRGB(20, 3))).isTrue();
        assertThat(estBleu(image.getRGB(20, 76))).isFalse();
    }

    /**
     * Les 8 orientations EXIF : où se retrouve le coin haut gauche de l'image stockée,
     * une fois l'image affichée correctement.
     */
    @ParameterizedTest
    @CsvSource({
            "1, haut-gauche", "2, haut-droit", "3, bas-droit", "4, bas-gauche",
            "5, haut-gauche", "6, haut-droit", "7, bas-droit", "8, bas-gauche"})
    void chaqueOrientationExifEstAppliquee(int orientation, String coinAttendu) throws Exception {
        BufferedImage stockee = new BufferedImage(6, 4, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < 6; x++) {
            for (int y = 0; y < 4; y++) {
                stockee.setRGB(x, y, Color.WHITE.getRGB());
            }
        }
        stockee.setRGB(0, 0, Color.RED.getRGB());

        BufferedImage affichee = redresser(stockee, orientation);
        int l = affichee.getWidth() - 1;
        int h = affichee.getHeight() - 1;
        int[] coin = switch (coinAttendu) {
            case "haut-gauche" -> new int[]{0, 0};
            case "haut-droit" -> new int[]{l, 0};
            case "bas-droit" -> new int[]{l, h};
            default -> new int[]{0, h};
        };

        assertThat(affichee.getRGB(coin[0], coin[1])).isEqualTo(Color.RED.getRGB());
        assertThat(affichee.getWidth()).isEqualTo(orientation >= 5 ? 4 : 6);
    }

    @Test
    void uneGrandeImageEstReduiteSansEtreDeformee() throws IOException {
        ImageTraitee image = traitement.traiter(png(3000, 1000));

        BufferedImage resultat = lire(image);
        assertThat(resultat.getWidth()).isEqualTo(TraitementImage.COTE_MAX_SORTIE);
        assertThat(resultat.getHeight()).isEqualTo(400);
    }

    @Test
    void unePetiteImageNEstPasAgrandie() throws IOException {
        BufferedImage resultat = lire(traitement.traiter(png(120, 90)));

        assertThat(resultat.getWidth()).isEqualTo(120);
        assertThat(resultat.getHeight()).isEqualTo(90);
    }

    @Test
    void unFichierRenommeEnJpgEstRefuse() throws IOException {
        // Un SVG contenant un script, renommé en .jpg : seul le contenu compte
        assertThatThrownBy(() -> traitement.traiter(ressource("faux.jpg")))
                .isInstanceOf(ImageInvalideException.class)
                .hasMessageContaining("JPEG, PNG et WebP");
    }

    @Test
    @Timeout(5)
    void uneBombeDeDecompressionEstRefuseeSansEtreDecodee() throws IOException {
        // 74 octets qui annoncent 50 000 x 50 000 pixels : 7,5 Go une fois décodée
        byte[] bombe = ressource("bombe.png");
        assertThat(bombe.length).isLessThan(100);

        assertThatThrownBy(() -> traitement.traiter(bombe))
                .isInstanceOf(ImageInvalideException.class)
                .hasMessageContaining("trop grande");
    }

    @Test
    void uneImageTronqueeEstRefusee() throws IOException {
        byte[] jpeg = ressource("photo-gps-orientation.jpg");

        assertThatThrownBy(() -> traitement.traiter(Arrays.copyOf(jpeg, 40)))
                .isInstanceOf(ImageInvalideException.class);
    }

    @Test
    void unFichierVideEstRefuse() {
        assertThatThrownBy(() -> traitement.traiter(new byte[0])).isInstanceOf(ImageInvalideException.class);
        assertThatThrownBy(() -> traitement.traiter(null)).isInstanceOf(ImageInvalideException.class);
    }

    @Test
    void unFichierTropLourdEstRefuseAvantToutDecodage() {
        byte[] lourd = new byte[(int) TraitementImage.TAILLE_MAX_OCTETS + 1];
        lourd[0] = (byte) 0xFF;
        lourd[1] = (byte) 0xD8;
        lourd[2] = (byte) 0xFF;

        assertThatThrownBy(() -> traitement.traiter(lourd)).isInstanceOf(ImageTropLourdeException.class);
    }

    // ---------- Outils ----------

    private static BufferedImage redresser(BufferedImage image, int orientation) throws Exception {
        var methode = TraitementImage.class.getDeclaredMethod("redresser", BufferedImage.class, int.class);
        methode.setAccessible(true);
        return (BufferedImage) methode.invoke(null, image, orientation);
    }

    private static boolean estBleu(int rgb) {
        Color c = new Color(rgb);
        return c.getBlue() > 150 && c.getRed() < 100;
    }

    private static byte[] png(int largeur, int hauteur) throws IOException {
        ByteArrayOutputStream octets = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(largeur, hauteur, BufferedImage.TYPE_INT_RGB), "png", octets);
        return octets.toByteArray();
    }

    private static BufferedImage lire(ImageTraitee image) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(image.contenu()));
    }

    private static Metadata metadonnees(byte[] octets) throws Exception {
        return ImageMetadataReader.readMetadata(new ByteArrayInputStream(octets));
    }

    private static byte[] ressource(String nom) throws IOException {
        try (InputStream flux = TraitementImageTest.class.getResourceAsStream("/images/" + nom)) {
            return flux.readAllBytes();
        }
    }
}
