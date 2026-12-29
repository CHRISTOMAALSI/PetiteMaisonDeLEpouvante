# ADR 003 : images stockées dans la base de chaque service

- **Statut** : accepté
- **Date** : 28/12/2026
- **Décideur** : Lead Developer

## Contexte

La boutique a besoin d'une photo par produit (incrément 2), puis les annonces de troc d'une photo envoyée par les membres. Les services tournent en plusieurs exemplaires que Kubernetes peut déplacer ou redémarrer : une image ne peut donc pas rester sur le disque d'un exemplaire.

Le volume attendu dans le prototype est modeste : quelques centaines de produits et d'annonces, une image chacun, réencodée et réduite à l'envoi (environ 100 à 200 Ko).

## Décision

Chaque service range ses images **dans sa propre base PostgreSQL**, dans une table dédiée : les octets, le type et la taille. Le service les sert lui-même, à travers la gateway (par exemple `GET /catalogue/produits/{id}/image`).

Exigences de sécurité, communes à tout envoi d'image :

1. **Types acceptés** : JPEG, PNG et WebP, identifiés par le contenu du fichier (ses premiers octets) et non par son extension. **Jamais de SVG**, qui peut contenir du JavaScript.
2. **Taille limitée** à 5 Mo, à la gateway comme dans le service.
3. **Réencodage systématique** : l'image est redimensionnée et réenregistrée par le service. Cela neutralise un fichier piégé et **supprime les métadonnées EXIF**, dont les coordonnées GPS que contiennent souvent les photos prises au téléphone (RGPD).
4. **Identifiants aléatoires** : le nom du fichier envoyé n'est jamais réutilisé.
5. **Mise en cache** : une image enregistrée ne change jamais (une nouvelle image reçoit un nouvel identifiant). Elle est servie avec `Cache-Control: public, max-age=31536000, immutable` : chaque navigateur ne la télécharge qu'une fois, ce qui protège la base. **Exception** : la photo d'une annonce de troc (US13) est modérée avec son annonce. Elle n'est mise en cache qu'**une heure**, pour qu'une photo retirée par la modération disparaisse vite des navigateurs.

## Alternatives écartées

| Alternative | Motif du rejet |
| --- | --- |
| Stockage objet compatible S3 dans le cluster (Garage, SeaweedFS) | Un composant de plus à installer, sécuriser, superviser et sauvegarder, sans besoin mesuré à ce volume. MinIO, la solution la plus connue, est de plus exclue : son édition communautaire n'est plus distribuée qu'en code source depuis octobre 2025, et son dépôt est archivé depuis avril 2026 |
| Disque partagé monté dans les pods (volume persistant) | Lié au stockage du cluster, difficile à sauvegarder de façon cohérente avec la base, et à partager entre plusieurs nœuds |
| Images hébergées chez un service tiers | Données des membres confiées à un tiers (RGPD), dépendance externe |

## Conséquences

- **Aucun composant supplémentaire** : la sauvegarde, la supervision et la sécurité de PostgreSQL couvrent déjà les images.
- **Cohérence transactionnelle** : un produit ou une annonce supprimés emportent leur image. La purge RGPD d'un membre se fait en une requête, sans image orpheline.
- **La base grossit** avec les images, et chaque premier affichage la sollicite. La mise en cache immuable et le réencodage limitent cet effet. PostgreSQL ayant été le composant le plus chargé au [test de charge](../2-realisation/test-de-charge.md), le test de l'incrément 2 surveillera ce point.
- **Critère de révision** : passer à un stockage objet S3 managé, hébergé en Europe, quand le volume d'images dépasse quelques gigaoctets, ou dès qu'arrivent les gros fichiers des versions suivantes (numéros du fanzine, vidéos Evil Ed). Le code d'accès aux images étant isolé dans chaque service, ce changement ne touchera ni l'API ni le front.
