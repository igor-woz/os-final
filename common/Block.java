package common;

/**
 * One contiguous region of memory: either owned by a process (or "OS"),
 * or a hole when owner is null. Used by MemoryMap and by the Ch 9 allocators.
 */
public class Block {

    public int start;
    public int size;
    public String owner;   // null = hole

    public Block(int start, int size, String owner) {
        this.start = start;
        this.size = size;
        this.owner = owner;
    }

    public int end() {
        return start + size;
    }

    public boolean isHole() {
        return owner == null;
    }

    @Override
    public String toString() {
        return (isHole() ? "hole" : owner) + "[" + start + "-" + end() + ")";
    }
}
