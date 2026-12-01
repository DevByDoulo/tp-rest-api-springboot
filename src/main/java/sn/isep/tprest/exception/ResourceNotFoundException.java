package sn.isep.tprest.exception;

/** Ressource (produit ou utilisateur) inexistante : 404. */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String resource, Long id) {
        super(resource + " introuvable (id=" + id + ")");
    }
}
