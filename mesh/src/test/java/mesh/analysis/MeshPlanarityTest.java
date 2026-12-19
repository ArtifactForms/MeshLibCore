package mesh.analysis;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import mesh.Mesh3D;

class MeshPlanarityTest {

  private static final double DEFAULT_TOLERANCE = 1e-5;

  @Test
  void hasPlanarFaces_returnsTrueForEmptyMesh() {
    assertTrue(MeshAnalysis.hasPlanarFaces(new Mesh3D()));
  }

  @Test
  void hasPlanarFaces_returnsTrueForSingleTriangle() {
    Mesh3D mesh = new Mesh3D();
    mesh.addVertex(0f, 0f, 0f);
    mesh.addVertex(1f, 0f, 0f);
    mesh.addVertex(0f, 1f, 0f);
    mesh.addFace(0, 1, 2);

    assertTrue(MeshAnalysis.hasPlanarFaces(mesh));
  }

  @Test
  void hasPlanarFaces_returnsTrueForCoplanarQuad() {
    assertTrue(MeshAnalysis.hasPlanarFaces(quad(2f, 2f, 2f, 2f)));
  }

  @Test
  void hasPlanarFaces_returnsFalseForWarpedQuad() {
    assertFalse(MeshAnalysis.hasPlanarFaces(quad(0f, 0f, 0.5f, 0f)));
  }

  @Test
  void hasPlanarFaces_returnsTrueForCoplanarPentagon() {
    assertTrue(MeshAnalysis.hasPlanarFaces(regularPolygon(5, 1.5f, 0f)));
  }

  @Test
  void hasPlanarFaces_returnsFalseForWarpedPentagon() {
    assertFalse(MeshAnalysis.hasPlanarFaces(regularPolygon(5, 0f, 0.05f)));
  }

  @Test
  void hasPlanarFaces_handlesLargeNGonsBeyondInitialBufferCapacity() {
    // Exceeds INITIAL_VERTEX_BUFFER_CAPACITY (32) to verify geometric buffer growth
    int sides = 40;
    assertTrue(MeshAnalysis.hasPlanarFaces(regularPolygon(sides, 0f, 0f)));
    assertFalse(MeshAnalysis.hasPlanarFaces(regularPolygon(sides, 0f, 0.02f)));
  }

  @Test
  void hasPlanarFaces_respectsToleranceBoundary() {
    Mesh3D mesh = quad(0f, 0f, 0.01f, 0f);

    assertFalse(MeshAnalysis.hasPlanarFaces(mesh, 1e-3));
    assertTrue(MeshAnalysis.hasPlanarFaces(mesh, 0.05));
  }

  @Test
  void hasPlanarFaces_enforcesDefaultToleranceAroundBoundary() {
    // Lifting one corner of a unit quad shifts the centroid AND tilts the cross-product normal,
    // yielding an orthogonal distance of ~0.5 * offset:
    // - 1.5e-5f -> distance ≈ 0.75e-5 < 1e-5 (planar)
    // - 2.5e-5f -> distance ≈ 1.25e-5 > 1e-5 (non-planar)
    Mesh3D withinDefault = quad(0f, 0f, 1.5e-5f, 0f);
    Mesh3D outsideDefault = quad(0f, 0f, 2.5e-5f, 0f);

    assertTrue(MeshAnalysis.hasPlanarFaces(withinDefault));
    assertFalse(MeshAnalysis.hasPlanarFaces(outsideDefault));
  }

  @Test
  void hasPlanarFaces_returnsFalseWhenAnyFaceIsNonPlanar() {
    Mesh3D mesh = new Mesh3D();
    // Face 0: planar quad
    mesh.addVertex(0f, 0f, 0f);
    mesh.addVertex(1f, 0f, 0f);
    mesh.addVertex(1f, 1f, 0f);
    mesh.addVertex(0f, 1f, 0f);
    mesh.addFace(0, 1, 2, 3);

    // Face 1: non-planar quad
    mesh.addVertex(2f, 0f, 0f);
    mesh.addVertex(3f, 0f, 0f);
    mesh.addVertex(3f, 1f, 0.25f);
    mesh.addVertex(2f, 1f, 0f);
    mesh.addFace(4, 5, 6, 7);

    assertFalse(MeshAnalysis.hasPlanarFaces(mesh, DEFAULT_TOLERANCE));
  }

  @Test
  void hasPlanarFaces_handlesPolygonWithCollinearLeadingVertices() {
    // First 3 vertices lie on a straight edge; 4th vertex defines the plane
    Mesh3D planarSubdividedEdge = new Mesh3D();
    planarSubdividedEdge.addVertex(0f, 0f, 0f);
    planarSubdividedEdge.addVertex(0.5f, 0f, 0f);
    planarSubdividedEdge.addVertex(1f, 0f, 0f);
    planarSubdividedEdge.addVertex(1f, 1f, 0f);
    planarSubdividedEdge.addVertex(0f, 1f, 0f);
    planarSubdividedEdge.addFace(0, 1, 2, 3, 4);

    Mesh3D nonPlanarSubdividedEdge = new Mesh3D();
    nonPlanarSubdividedEdge.addVertex(0f, 0f, 0f);
    nonPlanarSubdividedEdge.addVertex(0.5f, 0f, 0f);
    nonPlanarSubdividedEdge.addVertex(1f, 0f, 0f);
    nonPlanarSubdividedEdge.addVertex(1f, 1f, 0f);
    nonPlanarSubdividedEdge.addVertex(0f, 1f, 0.25f);
    nonPlanarSubdividedEdge.addFace(0, 1, 2, 3, 4);

    assertTrue(MeshAnalysis.hasPlanarFaces(planarSubdividedEdge));
    assertFalse(MeshAnalysis.hasPlanarFaces(nonPlanarSubdividedEdge));
  }

  @Test
  void hasPlanarFaces_detectsDegenerateCollinearFace() {
    // All vertices collinear -> no unique plane normal; naive cross-product normalization can NaN
    Mesh3D mesh = new Mesh3D();
    mesh.addVertex(0f, 0f, 0f);
    mesh.addVertex(1f, 0f, 0f);
    mesh.addVertex(2f, 0f, 0f);
    mesh.addVertex(3f, 0f, 0f);
    mesh.addFace(0, 1, 2, 3);

    assertFalse(MeshAnalysis.hasPlanarFaces(mesh));
  }

  @Test
  void hasPlanarFaces_detectsDuplicateVertexAndSubTriangleFaces() {
    Mesh3D duplicateVertex = new Mesh3D();
    duplicateVertex.addVertex(0f, 0f, 0f);
    duplicateVertex.addVertex(1f, 0f, 0f);
    duplicateVertex.addFace(0, 1, 0);

    Mesh3D twoVertexFace = new Mesh3D();
    twoVertexFace.addVertex(0f, 0f, 0f);
    twoVertexFace.addVertex(1f, 0f, 0f);
    twoVertexFace.addFace(0, 1);

    assertFalse(MeshAnalysis.hasPlanarFaces(duplicateVertex));
    assertFalse(MeshAnalysis.hasPlanarFaces(twoVertexFace));
  }

  @Test
  void hasPlanarFaces_returnsFalseForInvalidVertexCoordinates() {
    Mesh3D meshWithNaN = new Mesh3D();
    meshWithNaN.addVertex(0f, 0f, 0f);
    meshWithNaN.addVertex(Float.NaN, 0f, 0f);
    meshWithNaN.addVertex(0f, 1f, 0f);
    meshWithNaN.addFace(0, 1, 2);

    Mesh3D meshWithInf = new Mesh3D();
    meshWithInf.addVertex(0f, 0f, 0f);
    meshWithInf.addVertex(1f, 0f, 0f);
    meshWithInf.addVertex(0f, Float.POSITIVE_INFINITY, 0f);
    meshWithInf.addFace(0, 1, 2);

    assertFalse(MeshAnalysis.hasPlanarFaces(meshWithNaN));
    assertFalse(MeshAnalysis.hasPlanarFaces(meshWithInf));
  }

  @Test
  void hasPlanarFaces_handlesSelfIntersectingBowtieQuad() {
    // Coplanar in Z, yet self-intersecting in XY; catches winding-dependent checks
    Mesh3D mesh = new Mesh3D();
    mesh.addVertex(0f, 0f, 0f);
    mesh.addVertex(1f, 1f, 0f);
    mesh.addVertex(1f, 0f, 0f);
    mesh.addVertex(0f, 1f, 0f);
    mesh.addFace(0, 1, 2, 3);

    assertTrue(MeshAnalysis.hasPlanarFaces(mesh));
  }

  @Test
  void hasPlanarFaces_detectsSlantedPlaneDeviation() {
    // Tilted plane z = x + y; third vertex is offset along Z
    Mesh3D mesh = new Mesh3D();
    mesh.addVertex(0f, 0f, 0f);
    mesh.addVertex(1f, 0f, 1f);
    mesh.addVertex(1f, 1f, 2.05f);
    mesh.addVertex(0f, 1f, 1f);
    mesh.addFace(0, 1, 2, 3);

    assertFalse(MeshAnalysis.hasPlanarFaces(mesh, 1e-2));
  }

  @Test
  void hasPlanarFaces_catchesFloatingPointCancellationAtLargeCoordinates() {
    // Slanted plane (x - base) + (y - base) + (z - base) = 1 at large offset
    // Exposes catastrophic cancellation if plane equation is evaluated before localizing to origin
    float base = 1_000_000f;
    Mesh3D mesh = new Mesh3D();
    mesh.addVertex(base + 1f, base, base);
    mesh.addVertex(base, base + 1f, base);
    mesh.addVertex(base, base, base + 1f);
    mesh.addVertex(base + 0.5f, base + 0.5f, base);
    mesh.addFace(0, 1, 2, 3);

    assertTrue(MeshAnalysis.hasPlanarFaces(mesh, DEFAULT_TOLERANCE));
  }

  @Test
  void hasPlanarFaces_handlesMicroscopicScaleGeometry() {
    // Verifies scale-invariant degeneracy check does not falsely reject tiny valid faces
    float scale = 1e-7f;
    Mesh3D mesh = new Mesh3D();
    mesh.addVertex(0f, 0f, 0f);
    mesh.addVertex(scale, 0f, 0f);
    mesh.addVertex(scale, scale, 0f);
    mesh.addVertex(0f, scale, 0f);
    mesh.addFace(0, 1, 2, 3);

    assertTrue(MeshAnalysis.hasPlanarFaces(mesh, 1e-9));
  }

  @Test
  void hasPlanarFaces_handlesZeroToleranceAndFloatRoundingNoise() {
    // Exact float coordinates pass with strict 0.0 tolerance; tiny warp fails at 0.0
    Mesh3D exactPlanar = quad(0f, 0f, 0f, 0f);
    Mesh3D slightlyWarped = quad(0f, 0f, 1e-7f, 0f);

    assertTrue(MeshAnalysis.hasPlanarFaces(exactPlanar, 0.0));
    assertFalse(MeshAnalysis.hasPlanarFaces(slightlyWarped, 0.0));

    // Non-power-of-two float coordinates accumulate ~3e-8 IEEE 754 representation rounding
    Mesh3D nonPowerOfTwoSlanted = new Mesh3D();
    nonPowerOfTwoSlanted.addVertex(0.1f, 0.2f, 0.3f);
    nonPowerOfTwoSlanted.addVertex(0.4f, 0.2f, 0.6f);
    nonPowerOfTwoSlanted.addVertex(0.4f, 0.7f, 1.1f);
    nonPowerOfTwoSlanted.addVertex(0.1f, 0.7f, 0.8f);
    nonPowerOfTwoSlanted.addFace(0, 1, 2, 3);

    assertTrue(MeshAnalysis.hasPlanarFaces(nonPowerOfTwoSlanted, 1e-7));
  }

  @ParameterizedTest
  @ValueSource(
      doubles = {-1e-5, -1.0, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY})
  void hasPlanarFaces_rejectsInvalidTolerance(double tolerance) {
    Mesh3D mesh = quad(0f, 0f, 0f, 0f);

    assertThrows(
        IllegalArgumentException.class, () -> MeshAnalysis.hasPlanarFaces(mesh, tolerance));
  }

  @Test
  void hasPlanarFaces_rejectsNullMesh() {
    assertThrows(NullPointerException.class, () -> MeshAnalysis.hasPlanarFaces(null));
    assertThrows(
        NullPointerException.class, () -> MeshAnalysis.hasPlanarFaces(null, DEFAULT_TOLERANCE));
  }

  private static Mesh3D quad(float z0, float z1, float z2, float z3) {
    Mesh3D mesh = new Mesh3D();
    mesh.addVertex(0f, 0f, z0);
    mesh.addVertex(1f, 0f, z1);
    mesh.addVertex(1f, 1f, z2);
    mesh.addVertex(0f, 1f, z3);
    mesh.addFace(0, 1, 2, 3);
    return mesh;
  }

  private static Mesh3D regularPolygon(int sides, float baseZ, float lastVertexOffsetZ) {
    Mesh3D mesh = new Mesh3D();
    int[] indices = new int[sides];
    for (int i = 0; i < sides; i++) {
      double angle = 2.0 * Math.PI * i / sides;
      float z = (i == sides - 1) ? baseZ + lastVertexOffsetZ : baseZ;
      mesh.addVertex((float) Math.cos(angle), (float) Math.sin(angle), z);
      indices[i] = i;
    }
    mesh.addFace(indices);
    return mesh;
  }
}
