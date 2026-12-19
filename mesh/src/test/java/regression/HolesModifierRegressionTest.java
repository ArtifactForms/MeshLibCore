package regression;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import mesh.Face3D;
import mesh.Mesh3D;
import mesh.modifier.topology.HolesModifier;

/**
 * Regression test for a target face selection bug in {@link HolesModifier}.
 *
 * <p>Previously, {@link HolesModifier#modify(Mesh3D, java.util.Collection)} ignored the passed face
 * collection and copied {@code mesh.getFaces()} instead. This caused hole creation to be applied
 * globally to every face in the mesh rather than only the specified subset.
 *
 * <p>The issue became visible when modifying a single face on a multi-face mesh, where unselected
 * faces were unexpectedly inset and replaced.
 *
 * <p>The fix copies the provided {@code faces} collection directly, preserving untouched faces and
 * isolating the modification to the requested selection.
 *
 * <p>This test ensures that only the targeted faces are modified and will fail if the face
 * filtering logic regresses.
 */
public class HolesModifierRegressionTest {

  @Test
  public void modifySubsetOfFacesLeavesUnselectedFacesUnchanged() {
    Mesh3D mesh = new Mesh3D();
    // Face 0: Target quad
    mesh.addVertex(0f, 0f, 0f);
    mesh.addVertex(1f, 0f, 0f);
    mesh.addVertex(1f, 1f, 0f);
    mesh.addVertex(0f, 1f, 0f);
    mesh.addFace(0, 1, 2, 3);

    // Face 1: Unselected quad (must remain untouched)
    mesh.addVertex(2f, 0f, 0f);
    mesh.addVertex(3f, 0f, 0f);
    mesh.addVertex(3f, 1f, 0f);
    mesh.addVertex(2f, 1f, 0f);
    mesh.addFace(4, 5, 6, 7);

    Face3D targetFace = mesh.getFaceAt(0);
    Face3D untouchedFace = mesh.getFaceAt(1);

    new HolesModifier(0.5f).modify(mesh, List.of(targetFace));

    assertFalse(
        mesh.getFaces().contains(targetFace), "Target face must be replaced by inset frame quads.");
    assertTrue(
        mesh.getFaces().contains(untouchedFace),
        "Unselected face must remain untouched when modifying a face subset.");
    assertEquals(
        5,
        mesh.getFaceCount(),
        "Mesh must contain 4 frame quads from the target face plus 1 untouched face.");
  }
}
