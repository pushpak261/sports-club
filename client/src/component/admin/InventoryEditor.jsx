import React, { useEffect, useState } from "react";
import ApiService from "../../service/ApiService";

export default function InventoryEditor({ productId }) {
    const [available, setAvailable] = useState(null);
    const [quantity, setQuantity] = useState("");
    const [busy, setBusy] = useState(false);
    const [message, setMessage] = useState("");

    useEffect(() => {
        let active = true;
        ApiService.getStock(productId).then(stock => {
            if (active) {
                setAvailable(stock.available);
                setQuantity(String(stock.available));
            }
        }).catch(() => { if (active) setMessage("Stock unavailable"); });
        return () => { active = false; };
    }, [productId]);

    async function save(event) {
        event.preventDefault();
        const value = Number(quantity);
        if (quantity.trim() === "" || !Number.isInteger(value) || value < 0 || value > 2147483647) {
            setMessage("Enter a nonnegative whole number.");
            return;
        }
        if (!window.confirm("Set available inventory to " + value + " units? This replaces the current count.")) return;
        setBusy(true);
        setMessage("");
        try {
            const stock = await ApiService.setStock(productId, value);
            setAvailable(stock.available);
            setQuantity(String(stock.available));
            setMessage("Inventory saved");
        } catch (error) {
            setMessage(error.response?.data?.message || "Unable to save inventory");
        } finally {
            setBusy(false);
        }
    }

    return (
        <form className="inventory-editor" onSubmit={save}>
            <label htmlFor={"stock-" + productId}>Stock: {available ?? "—"}</label>
            <input id={"stock-" + productId} aria-label={"New stock for product " + productId}
                type="number" min="0" max="2147483647" step="1" value={quantity}
                disabled={busy || available === null} onChange={e => setQuantity(e.target.value)} required />
            <button className="product-btn" disabled={busy || available === null} type="submit">
                {busy ? "Saving..." : "Set stock"}
            </button>
            <span role="status">{message}</span>
        </form>
    );
}
