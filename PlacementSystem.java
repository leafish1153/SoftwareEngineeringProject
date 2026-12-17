package my_java_project;

/*
Placement System for Warehouses
Ethan Oh, Baron Yuan
December 15, 2026
Greedy-based heuristic considered by box density and floor area
*/

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;

import javax.swing.Box;

import courierManagementSystem.ReceivingSystem;

public class PlacementSystem {
    private ArrayList<Warehouse> warehouses;
    private HashMap<Box, Truck> forcedBoxes;
    private HashSet<Box> unplaceable;
    private ReceivingSystem receiving;

    public PlacementSystem(ReceivingSystem receiving) {
        this.receiving = receiving;
        this.warehouses = receiving.getWarehouses();
        this.forcedBoxes = new HashMap<>();
        this.unplaceable = new HashSet<>();
    }

    public void placeBoxes() {
        ArrayList<Box> forcedList = new ArrayList<>(forcedBoxes.keySet());
        forcedList.sort((b1, b2) -> Integer.compare(b2.getWidth()*b2.getLength(), b1.getWidth()*b1.getLength()));
        for (Warehouse warehouse : warehouses) {
            //First check what boxes must be placed in certain trucks
            for (Box b : forcedList) {
                if (warehouse.boxes.contains(b)) {
                    Truck forcedTruck = forcedBoxes.get(b);
                if (forcedTruck.canFit(b)) {
                    placeBox(b, forcedTruck, warehouse);
                }
                else {
                    unplaceable.add(b);
                }
                } 
            }
            //now place other boxes in a greedy algorithm
            ArrayList<Box> toAdd = new ArrayList<>(warehouse.boxes);
            //Sort by biggest floor area taken up first; place biggest boxes first
            toAdd.sort((b1, b2) -> Integer.compare(b2.getWidth()*b2.getLength(), b1.getWidth()*b1.getLength()));
            for (Box b : toAdd) {
                //dont consider unshippable boxes
                if (!b.getShippable()) {
                    unplaceable.add(b);
                    continue;
                }
                if (unplaceable.contains(b)) {continue;}
                //find best truck based on which truck's available density is closest to the box's
                Truck bestTruck = null;
                double bestDifferential = 1000000;
                for (Truck t : warehouse.trucks) {
                    if (t.canFit(b)) {
                        double curDiff = getBoxDensity(b) - getTargetDensity(t);
                        //note target density includes all free  space including a random 1x1, so true target is lower
                        //thus weight boxes under the density better (skew it to be lower)
                        if (curDiff <= 0) {
                            curDiff = curDiff*(-0.8);
                        }
                        if (curDiff < bestDifferential) {
                            bestDifferential = curDiff;
                            bestTruck = t;
                        }
                    }
                }
                if (bestTruck == null) { //doesnt fit in any truck
                    unplaceable.add(b);
                }
                else {
                    placeBox(b, bestTruck, warehouse);
                }
            }
        }
    }

    private void placeBox(Box box, Truck truck, Warehouse warehouse) {
        int[] coord = findPlacement(box, truck);
        if (coord == null) {
            unplaceable.add(box);
            return;
        }

        truck.addBox(box);
        if (box.getInTruck() == truck) {
            warehouse.boxes.remove(box);
            box.setXPos(coord[0]);
            box.setYPos(coord[1]);
        }
    }

    //place at first valid position found, which is at the back of the truck (work back forward)
    private int[] findPlacement(Box b, Truck t) {
        boolean[][] grid = new boolean[t.getLength()][t.getWidth()]; //2d grid again
        for (Box p : t.getBoxes()) {
            int startR = p.getYPos();
            int startC = p.getXPos();
            int pRows = p.getLength();
            int pCols = p.getWidth();
            for (int r = startR; r < startR + pRows && r < t.getLength(); r++) {
                for (int c = startC; c < startC + pCols && c < t.getWidth(); c++) {
                    if (r >= 0 && c >= 0) {
                        grid[r][c] = true;
                    }
                }
            }
        }
        for (int r = 0; r <= t.getLength() - b.getLength(); r++) {
            for (int c = 0; c <= t.getWidth() - b.getWidth(); c++) {
                boolean fitsHere = true;
                for (int travY = 0; travY < b.getLength() && fitsHere; travY++) {
                    for (int travX = 0; travX < b.getWidth(); travX++) {
                        if (grid[r + travY][c + travX]) {
                            fitsHere = false;
                            break;
                        }
                    }
                }
                if (fitsHere) {
                    return new int[] {c, r};
                }
            }
        }
        return null;
    }

    public void forceBox(Truck truck, Box box) {
        forcedBoxes.put(box, truck);
    }

    private double getTargetDensity(Truck t) {
        int remainingSpace = t.getWidth()*t.getLength();
        for (Box b : t.getBoxes()) {
            remainingSpace -= b.getLength()*b.getWidth();
        }
        return ((double) t.getMaxWeight() - t.getWeight()) / remainingSpace;
    }
    private double getBoxDensity(Box b) {
        return ((double) b.getWeight()) / ((b.getLength())*(b.getWidth()));
    }
    public ArrayList<Warehouse> getWarehouses() {
        return receiving.getWarehouses();
    }
    public ArrayList<BoxType> getBoxTypes() {
        return new ArrayList<>(receiving.getTypes().values());
    }
    public Warehouse findWarehouse(int id) {
        for (Warehouse w : warehouses) {
            if (w.getId() == id) {
                return w;
            }
        }
        return null;
    }
    public Truck findTruck(String id) {
        for (Warehouse w : warehouses) {
            Truck truck = w.findTruck(id);
            if (truck != null) {
                return truck;
            }
        }
        return null;
    }
    public String addBox(int warehouseID, String boxID, String typeName, int weight) {
    	Warehouse warehouse = findWarehouse(warehouseID);
    	
    	if (warehouse == null) {
    		return "Warehouse could not be found";
    	}
    	if (!receiving.inputBox(boxID, typeName, weight)) {
    		return "Not able to add box. Please check the box information.";
    	}
    	Box box = receiving.getBoxes().get(receiving.getBoxes().size()-1);
    	receiving.addBox(box, warehouseID);
    	return null;
    }
    public String addTruck(int warehouseID, String truckID, int length, int width, int height, int maxWeight) {
    	Warehouse warehouse = findWarehouse(warehouseID);
    	if (warehouse == null) {
    		return "Warehouse could not be found";
    	}
    	if (! receiving.inputTruck(length, width, maxWeight, height, truckID)) {
    		return "Not able to add truck. Please check the truck information";
    	}
    	Truck truck = receiving.getTrucks().get(receiving.getTrucks().size() - 1);
        receiving.addTruck(truck, warehouseID);
        return null;
    }
    /**
     * moves box to another warehouse
     */
    public String moveBoxToWarehouse(String boxID, int warehouseID) {
    	Warehouse destination = findWarehouse (warehouseID);
    	if (destination == null) {
    		return "Destination warehouse could not be found";
    		
    	}
    	Box box = null;
    	boolean found = false;
    	for (Box b : receiving.getBoxes() ) {
    		if (b.getId().equals(boxID)) {
    			box = b;
    			found = true;
    		}
    	}
    	if (! found) {
    		return "Box not found.";
    	}
    	if (box.getInTruck()!= null) {
    		box.getInTruck().removeBox(box);
    	}
    	//remove box from all warehouses
    	for (Warehouse warehouse : warehouses) {
    		warehouse.boxes.remove(box);
    	}
    	destination.boxes.add(box);
    	return null;
    }
    public String moveBoxToTruck(String boxID, String truckID) {
    	Box box = null;
    	boolean found = false;
    	for (Box b : receiving.getBoxes()) {
    		if (b.getId().equals(boxID)) {
    			box = b;
    			found = true;
    		}
    	}
    	if (box == null) {
    		return "Box not found";
    	}
    	if (!found) {
    		return "Box not found";
    	}
    	Truck destination = findTruck(truckID);
    	if (destination == null) {
    		return "Truck not found";
    	}
    	if (!box.getShippable()) {
    		return "this box cannot be shipped";
    	}
    	if (box.getInTruck()==destination) {
    		return "Box is already in this truck";
    	}
    	for (Warehouse warehouse : warehouses) {
    		warehouse.boxes.remove(box);
    	}
    	destination.addBox(box);
    	return null;
    }
    public String removeBox(String boxID) {
    	Box box = null;
    	boolean found = false;
    	for (Box b : receiving.getBoxes()) {
    		if (b.getId().equals(boxID)) {
    			box = b;
    			found = true;
    		}
    	}
    	if (box == null) {
    		return "box not found";
    	}
    	receiving.removeBox(box);
    	return null;
    }
    public String removeTruck (String truckID) {
    	Truck truck = findTruck(truckID);
    	if (truck == null) {
    		return "Truck not found";
    	}
    	if (!truck.getBoxes().isEmpty()) {
    		return "Please remove all boxes from this truck first";
    	}
    	receiving.removeTruck(truck);
    	return null;
    }
    public String getBoxTypeName(BoxType type) {
    	return receiving.getTypeName(type);
    }
}
