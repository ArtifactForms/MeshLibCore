package mesh.creator.archimedian;

import mesh.Mesh3D;
import mesh.creator.IMeshCreator;

/**
 * Creates a cuboctahedron, an Archimedean solid consisting of 8 equilateral triangular faces, 6
 * square faces, 12 vertices, and 24 edges.
 *
 * <p>The cuboctahedron is centered at the origin and aligned with the coordinate axes. Its vertices
 * are positioned at permutations of {@code (±a, ±a, 0)}, where {@code a} is the coordinate factor.
 *
 * <p>The edge length {@code L} is related to the coordinate factor by {@code L = a * sqrt(2)}. The
 * default constructor uses {@code a = 1}, resulting in an edge length of {@code sqrt(2)}.
 *
 * <p>Use the parameterized constructor to create a cuboctahedron with a specific edge length.
 */
public class CuboctahedronCreator implements IMeshCreator {

  /** Square root of two, used to calculate the coordinate factor from the desired edge length. */
  private static final float SQRT_TWO = (float) Math.sqrt(2);

  /** Coordinate factor determining the size of the cuboctahedron. */
  private final float coordinateFactor;

  /**
   * Creates a cuboctahedron with the default coordinate factor of {@code 1}.
   *
   * <p>The resulting cuboctahedron has an edge length of {@code sqrt(2)}.
   */
  public CuboctahedronCreator() {
    this.coordinateFactor = 1.0f;
  }

  /**
   * Creates a cuboctahedron with the specified edge length.
   *
   * <p>The coordinate factor is calculated as {@code edgeLength / sqrt(2)}.
   *
   * @param edgeLength the desired edge length; must be finite and greater than zero
   * @throws IllegalArgumentException if {@code edgeLength} is not finite or is less than or equal
   *     to zero
   */
  public CuboctahedronCreator(float edgeLength) {
    if (!Float.isFinite(edgeLength) || edgeLength <= 0.0f) {
      throw new IllegalArgumentException("Edge length must be finite and greater than zero.");
    }

    // Mathematically, the edge length of a cuboctahedron with coordinate factor 'a'
    // is a * sqrt(2). Therefore, to get the desired edgeLength, we divide by sqrt(2).
    this.coordinateFactor = edgeLength / SQRT_TWO;
  }

  /**
   * Creates a new cuboctahedron mesh.
   *
   * <p>The mesh consists of 12 vertices and 14 faces (8 triangles and 6 quadrilaterals).
   *
   * @return a newly created cuboctahedron mesh
   */
  @Override
  public Mesh3D create() {
    Mesh3D mesh = new Mesh3D();
    createVertices(mesh);
    createFaces(mesh);
    return mesh;
  }

  /**
   * Adds the 12 vertices of the cuboctahedron to the mesh.
   *
   * <p>All vertices are positioned symmetrically around the origin using the configured coordinate
   * factor.
   *
   * @param mesh the mesh to which the vertices are added
   */
  private void createVertices(Mesh3D mesh) {
    float f = coordinateFactor;

    mesh.addVertex(0, -f, +f);
    mesh.addVertex(+f, 0, +f);
    mesh.addVertex(0, +f, +f);
    mesh.addVertex(-f, 0, +f);
    mesh.addVertex(+f, -f, 0);
    mesh.addVertex(+f, +f, 0);
    mesh.addVertex(-f, +f, 0);
    mesh.addVertex(-f, -f, 0);
    mesh.addVertex(0, -f, -f);
    mesh.addVertex(+f, 0, -f);
    mesh.addVertex(0, +f, -f);
    mesh.addVertex(-f, 0, -f);
  }

  /**
   * Adds all 14 faces of the cuboctahedron to the mesh.
   *
   * <p>The triangular and quadrilateral faces are created separately.
   *
   * @param mesh the mesh to which the faces are added
   */
  private void createFaces(Mesh3D mesh) {
    createTriangularFaces(mesh);
    createQuadFaces(mesh);
  }

  /**
   * Adds the 8 equilateral triangular faces to the mesh.
   *
   * @param mesh the mesh to which the faces are added
   */
  private void createTriangularFaces(Mesh3D mesh) {
    mesh.addFace(0, 4, 1);
    mesh.addFace(1, 5, 2);
    mesh.addFace(2, 6, 3);
    mesh.addFace(3, 7, 0);
    mesh.addFace(4, 8, 9);
    mesh.addFace(7, 11, 8);
    mesh.addFace(5, 9, 10);
    mesh.addFace(6, 10, 11);
  }

  /**
   * Adds the 6 square faces to the mesh.
   *
   * @param mesh the mesh to which the faces are added
   */
  private void createQuadFaces(Mesh3D mesh) {
    mesh.addFace(0, 1, 2, 3);
    mesh.addFace(4, 9, 5, 1);
    mesh.addFace(2, 5, 10, 6);
    mesh.addFace(3, 6, 11, 7);
    mesh.addFace(0, 7, 8, 4);
    mesh.addFace(8, 11, 10, 9);
  }
}
